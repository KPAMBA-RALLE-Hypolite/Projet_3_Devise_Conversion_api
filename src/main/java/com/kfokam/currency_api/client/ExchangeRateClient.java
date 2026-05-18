package com.kfokam.currency_api.client;

import com.kfokam.currency_api.config.ExchangeRateApiProperties;
import com.kfokam.currency_api.exception.CurrencyExceptions.*;
import com.kfokam.currency_api.model.ExchangeRateApiResponse;
import io.netty.handler.timeout.ReadTimeoutException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientRequestException;
import org.springframework.web.reactive.function.client.WebClientResponseException;

import java.util.Map;

import static com.kfokam.currency_api.config.CacheConfig.EXCHANGE_RATES_CACHE;

/**
 * Client HTTP vers l'API externe ExchangeRate-API.
 *
 * <p>Responsabilités :</p>
 * <ul>
 *   <li>Appeler l'endpoint {@code GET /{apiKey}/latest/{baseCode}}</li>
 *   <li>Mettre en cache la réponse {@link EXCHANGE_RATES_CACHE} pour N minutes</li>
 *   <li>Convertir les erreurs HTTP/réseau en exceptions métier typées</li>
 * </ul>
 *
 * <h2>URL de l'API externe appelée</h2>
 * <pre>
 *   GET https://v6.exchangerate-api.com/v6/{apiKey}/latest/{baseCurrency}
 *   Exemple : https://v6.exchangerate-api.com/v6/abc123/latest/EUR
 * </pre>
 *
 * <h2>Stratégie de cache</h2>
 * <p>{@code @Cacheable} met en cache le résultat par {@code baseCurrency}.
 * Le cache Caffeine expire après 30 minutes (configurable).
 * Si {@code "EUR"} est déjà en cache, l'appel à l'API externe est évité.</p>
 *
 * <h2>Gestion des erreurs</h2>
 * <table>
 *   <tr><th>Situation</th><th>Exception levée</th></tr>
 *   <tr><td>Devise inconnue (error-type: unsupported-code)</td><td>{@link CurrencyNotFoundException}</td></tr>
 *   <tr><td>Clé API invalide</td><td>{@link ApiKeyException}</td></tr>
 *   <tr><td>Quota API dépassé</td><td>{@link ApiKeyException}</td></tr>
 *   <tr><td>Timeout réseau</td><td>{@link ExternalApiTimeoutException}</td></tr>
 *   <tr><td>API externe down</td><td>{@link ExternalApiUnavailableException}</td></tr>
 * </table>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ExchangeRateClient {

    private final WebClient exchangeRateWebClient;
    private final ExchangeRateApiProperties apiProperties;

    /**
     * Récupère tous les taux de change pour une devise source.
     *
     * <p>Le résultat est mis en cache par {@code baseCurrency}.
     * Un deuxième appel avec "EUR" ne contactera pas l'API externe
     * si le premier résultat est encore valide.</p>
     *
     * @param baseCurrency code ISO de la devise source (ex: "EUR")
     * @return la map des taux de change (ex: {"USD": 1.08, "XAF": 655.96, ...})
     * @throws CurrencyNotFoundException        si la devise n'est pas reconnue
     * @throws ExternalApiUnavailableException  si l'API externe est indisponible
     * @throws ExternalApiTimeoutException      si l'appel dépasse le timeout
     * @throws ApiKeyException                  si la clé API est invalide ou quota dépassé
     */
    @Cacheable(value = EXCHANGE_RATES_CACHE, key = "#baseCurrency")
    public Map<String, Double> fetchRates(String baseCurrency) {
        log.info("Appel API externe — taux de change pour la devise source : {}", baseCurrency);

        ExchangeRateApiResponse response = callExternalApi(baseCurrency);
        validateApiResponse(response, baseCurrency);

        log.info("Taux de change reçus pour {} — {} devises disponibles",
                baseCurrency, response.getConversionRates().size());

        return response.getConversionRates();
    }

    // =========================================================================
    //  Méthodes privées
    // =========================================================================

    /**
     * Effectue l'appel HTTP vers l'API ExchangeRate via WebClient.
     *
     * <p>Pattern d'URL : {@code /{apiKey}/latest/{baseCurrency}}</p>
     *
     * @param baseCurrency code de la devise source
     * @return la réponse brute désérialisée
     */
    private ExchangeRateApiResponse callExternalApi(String baseCurrency) {
        try {
            return exchangeRateWebClient.get()
                    .uri("/{apiKey}/latest/{base}", apiProperties.getKey(), baseCurrency)
                    .retrieve()
                    // Spring WebClient lance WebClientResponseException pour les 4xx/5xx
                    .bodyToMono(ExchangeRateApiResponse.class)
                    // Bloquer de façon synchrone (notre API REST MVC n'est pas réactive)
                    .block();

        } catch (WebClientRequestException ex) {
            // Erreur réseau : timeout, connexion refusée, DNS introuvable
            if (isTimeoutCause(ex)) {
                log.error("Timeout lors de l'appel à ExchangeRate-API pour '{}' : {}",
                        baseCurrency, ex.getMessage());
                throw new ExternalApiTimeoutException(apiProperties.getReadTimeoutSeconds());
            }
            log.error("Erreur réseau lors de l'appel à ExchangeRate-API : {}", ex.getMessage());
            throw new ExternalApiUnavailableException(
                    "Impossible de joindre le service distant : " + ex.getMessage(), ex);

        } catch (WebClientResponseException ex) {
            // Erreur HTTP de l'API externe (4xx, 5xx)
            log.error("Erreur HTTP {} depuis ExchangeRate-API : {}",
                    ex.getStatusCode(), ex.getMessage());
            throw new ExternalApiUnavailableException(
                    "L'API externe a retourné une erreur HTTP " + ex.getStatusCode().value());
        }
    }

    /**
     * Valide la réponse de l'API externe et lève des exceptions métier si nécessaire.
     *
     * <p>L'API ExchangeRate retourne toujours HTTP 200, même en cas d'erreur.
     * Il faut donc inspecter le champ {@code result} de la réponse JSON.</p>
     *
     * @param response     la réponse brute de l'API
     * @param baseCurrency la devise demandée (pour le message d'erreur)
     */
    private void validateApiResponse(ExchangeRateApiResponse response, String baseCurrency) {
        if (response == null) {
            throw new ExternalApiUnavailableException("Réponse vide reçue de l'API externe");
        }

        if (!response.isSuccess()) {
            String errorType = response.getErrorType();
            log.warn("Erreur API externe — type: '{}', devise: '{}'", errorType, baseCurrency);

            switch (errorType != null ? errorType : "unknown") {
                case "unsupported-code" ->
                    throw new CurrencyNotFoundException(baseCurrency);
                case "invalid-key" ->
                    throw new ApiKeyException("Clé API invalide (invalid-key)");
                case "inactive-account" ->
                    throw new ApiKeyException("Compte API inactif (inactive-account)");
                case "quota-reached" ->
                    throw new ApiKeyException("Quota mensuel dépassé (quota-reached)");
                default ->
                    throw new ExternalApiUnavailableException("Erreur inconnue : " + errorType);
            }
        }

        if (response.getConversionRates() == null || response.getConversionRates().isEmpty()) {
            throw new ExternalApiUnavailableException(
                    "Aucun taux de change reçu pour la devise " + baseCurrency);
        }
    }

    /**
     * Détermine si une exception réseau est due à un timeout.
     *
     * @param ex l'exception WebClient
     * @return true si la cause est un timeout de lecture
     */
    private boolean isTimeoutCause(WebClientRequestException ex) {
        Throwable cause = ex.getCause();
        while (cause != null) {
            if (cause instanceof ReadTimeoutException
                    || cause instanceof java.util.concurrent.TimeoutException) {
                return true;
            }
            cause = cause.getCause();
        }
        return false;
    }
}
