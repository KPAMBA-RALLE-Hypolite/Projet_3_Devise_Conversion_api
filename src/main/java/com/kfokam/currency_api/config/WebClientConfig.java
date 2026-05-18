package com.kfokam.currency_api.config;

import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;

import java.time.Duration;
import java.util.concurrent.TimeUnit;

/**
 * Configuration du bean {@link WebClient} utilisé pour appeler l'API externe.
 *
 * <p>Ce WebClient est configuré avec :</p>
 * <ul>
 *   <li><strong>URL de base</strong> : l'URL de l'API ExchangeRate injectée depuis les propriétés</li>
 *   <li><strong>Timeouts Netty</strong> : connexion et lecture configurables</li>
 *   <li><strong>En-têtes par défaut</strong> : Accept: application/json</li>
 *   <li><strong>Filtres de logging</strong> : log des requêtes et réponses sortantes en DEBUG</li>
 * </ul>
 *
 * <p>L'utilisation d'un bean partagé (singleton) permet la réutilisation
 * de la connexion HTTP et des ressources sous-jacentes (pool Netty).</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class WebClientConfig {

    private final com.kfokam.currency_api.config.ExchangeRateApiProperties apiProperties;

    /**
     * Crée et configure le bean {@link WebClient} pour l'API ExchangeRate.
     *
     * @return le WebClient configuré, prêt à l'emploi
     */
    @Bean
    public WebClient exchangeRateWebClient() {

        // Configurer le client HTTP Reactor Netty avec les timeouts
        HttpClient httpClient = HttpClient.create()
                // Timeout de connexion TCP
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS,
                        apiProperties.getConnectTimeoutSeconds() * 1000)
                // Timeouts de réponse (read/write)
                .doOnConnected(conn -> conn
                        .addHandlerLast(new ReadTimeoutHandler(
                                apiProperties.getReadTimeoutSeconds(), TimeUnit.SECONDS))
                        .addHandlerLast(new WriteTimeoutHandler(
                                apiProperties.getReadTimeoutSeconds(), TimeUnit.SECONDS))
                )
                // Timeout global de réponse
                .responseTimeout(Duration.ofSeconds(apiProperties.getReadTimeoutSeconds()));

        return WebClient.builder()
                // URL de base = https://v6.exchangerate-api.com/v6
                .baseUrl(apiProperties.getBaseUrl())
                // Connecteur HTTP Netty avec timeouts configurés
                .clientConnector(new ReactorClientHttpConnector(httpClient))
                // En-tête par défaut : on attend du JSON
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
                // Filtre de logging des requêtes sortantes
                .filter(logRequest())
                // Filtre de logging des réponses reçues
                .filter(logResponse())
                .build();
    }

    /**
     * Filtre de log des requêtes HTTP sortantes vers l'API externe.
     *
     * @return le filtre de log des requêtes
     */
    private ExchangeFilterFunction logRequest() {
        return ExchangeFilterFunction.ofRequestProcessor(clientRequest -> {
            log.debug("→ WebClient Request : {} {}", clientRequest.method(), clientRequest.url());
            return Mono.just(clientRequest);
        });
    }

    /**
     * Filtre de log des réponses HTTP reçues de l'API externe.
     *
     * @return le filtre de log des réponses
     */
    private ExchangeFilterFunction logResponse() {
        return ExchangeFilterFunction.ofResponseProcessor(clientResponse -> {
            log.debug("← WebClient Response : HTTP {}", clientResponse.statusCode());
            return Mono.just(clientResponse);
        });
    }
}
