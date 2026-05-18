package com.kfokam.currency_api.service;

import com.kfokam.currency_api.client.ExchangeRateClient;
import com.kfokam.currency_api.dto.CurrencyDTOs.*;
import com.kfokam.currency_api.exception.CurrencyExceptions.CurrencyNotFoundException;
import com.kfokam.currency_api.util.CurrencyCodeValidator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Service métier de conversion de devises.
 *
 * <p>Ce service orchestre :</p>
 * <ol>
 *   <li>La normalisation et validation des codes de devises</li>
 *   <li>La récupération des taux de change via {@link ExchangeRateClient}</li>
 *   <li>Le calcul de la conversion avec {@link BigDecimal} (précision financière)</li>
 *   <li>La construction de la réponse enrichie</li>
 * </ol>
 *
 * <h2>Précision financière avec BigDecimal</h2>
 * <p>Les montants d'argent ne doivent JAMAIS être manipulés avec {@code double}
 * ou {@code float} en Java (problèmes de précision en virgule flottante).
 * {@link BigDecimal} avec {@link RoundingMode#HALF_UP} est la norme en finance.</p>
 *
 * <p>Exemple de bug avec double :</p>
 * <pre>
 *   double d = 0.1 + 0.2; // → 0.30000000000000004 (FAUX !)
 *   BigDecimal bd = new BigDecimal("0.1").add(new BigDecimal("0.2")); // → 0.3 (CORRECT)
 * </pre>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CurrencyConversionService {

    /** Nombre de décimales pour les montants convertis. */
    private static final int AMOUNT_SCALE = 2;

    /** Nombre de décimales pour les taux de change (plus de précision). */
    private static final int RATE_SCALE = 6;

    /** Mode d'arrondi standard en comptabilité (0.5 → vers le haut). */
    private static final RoundingMode ROUNDING_MODE = RoundingMode.HALF_UP;

    private final ExchangeRateClient exchangeRateClient;

    // =========================================================================
    //  CONVERSION
    // =========================================================================

    /**
     * Convertit un montant d'une devise source vers une devise cible.
     *
     * <p>Algorithme :</p>
     * <pre>
     *   montant_cible = montant_source × taux(source → cible)
     * </pre>
     *
     * @param request les paramètres de conversion (from, to, amount)
     * @return la réponse détaillée avec montant converti, taux appliqué et formule
     * @throws CurrencyNotFoundException si l'une des devises est inconnue
     */
    public ConversionResponse convert(ConversionRequest request) {

        // 1. Normaliser les codes de devises (majuscules, trim)
        String fromCode = CurrencyCodeValidator.normalize(request.getFrom());
        String toCode   = CurrencyCodeValidator.normalize(request.getTo());
        BigDecimal amount = request.getAmount();

        log.info("Conversion demandée : {} {} → {}", amount, fromCode, toCode);

        // 2. Cas trivial : même devise → taux = 1, pas d'appel API nécessaire
        if (CurrencyCodeValidator.areSameCurrency(fromCode, toCode)) {
            log.debug("Conversion identique ({} → {}) — taux appliqué : 1.0", fromCode, toCode);
            return buildSameCurrencyResponse(fromCode, toCode, amount);
        }

        // 3. Récupérer les taux de change pour la devise source
        //    (mis en cache 30 min par ExchangeRateClient)
        Map<String, Double> rates = exchangeRateClient.fetchRates(fromCode);

        // 4. Vérifier que la devise cible est supportée
        if (!rates.containsKey(toCode)) {
            log.warn("Devise cible '{}' absente des taux retournés pour '{}'", toCode, fromCode);
            throw new CurrencyNotFoundException(toCode);
        }

        // 5. Calculer la conversion avec BigDecimal pour la précision financière
        double rawRate = rates.get(toCode);
        BigDecimal rate = BigDecimal.valueOf(rawRate);
        BigDecimal convertedAmount = amount
                .multiply(rate)
                .setScale(AMOUNT_SCALE, ROUNDING_MODE);

        // 6. Calculer le taux inverse (1 cible = X source)
        BigDecimal inverseRate = BigDecimal.ONE
                .divide(rate, RATE_SCALE, ROUNDING_MODE);

        // 7. Construire la formule lisible
        String formula = String.format(
                "%s %s × %s = %s %s",
                amount.toPlainString(), fromCode,
                rate.setScale(RATE_SCALE, ROUNDING_MODE).stripTrailingZeros().toPlainString(),
                convertedAmount.toPlainString(), toCode
        );

        log.info("Conversion réussie : {} {} = {} {} (taux: {})",
                amount, fromCode, convertedAmount, toCode, rawRate);

        return ConversionResponse.builder()
                .fromCurrency(fromCode)
                .toCurrency(toCode)
                .originalAmount(amount)
                .convertedAmount(convertedAmount)
                .exchangeRate(rate.setScale(RATE_SCALE, ROUNDING_MODE).doubleValue())
                .inverseRate(inverseRate.doubleValue())
                .formula(formula)
                .convertedAt(LocalDateTime.now())
                .rateSource("ExchangeRate-API (cache 30 min)")
                .build();
    }

    // =========================================================================
    //  LISTER LES TAUX D'UNE DEVISE
    // =========================================================================

    /**
     * Retourne tous les taux de change disponibles pour une devise source.
     *
     * <p>Utile pour les clients qui veulent afficher un tableau de taux
     * ou sélectionner une devise cible.</p>
     *
     * @param baseCurrency code ISO de la devise de base (ex: "EUR")
     * @return tous les taux disponibles avec métadonnées
     * @throws CurrencyNotFoundException si la devise n'est pas reconnue
     */
    public RatesResponse getRates(String baseCurrency) {
        String normalizedCode = CurrencyCodeValidator.normalize(baseCurrency);
        log.info("Récupération de tous les taux pour : {}", normalizedCode);

        Map<String, Double> rates = exchangeRateClient.fetchRates(normalizedCode);

        return RatesResponse.builder()
                .baseCurrency(normalizedCode)
                .rates(rates)
                .currencyCount(rates.size())
                .retrievedAt(LocalDateTime.now())
                .build();
    }

    // =========================================================================
    //  Méthodes privées utilitaires
    // =========================================================================

    /**
      * Construit la réponse pour une conversion de même devise (EUR → EUR).
      * Taux = 1, montant converti = montant original.
      */
    private ConversionResponse buildSameCurrencyResponse(
            String fromCode, String toCode, BigDecimal amount) {

        BigDecimal scaledAmount = amount.setScale(AMOUNT_SCALE, ROUNDING_MODE);

        return ConversionResponse.builder()
                .fromCurrency(fromCode)
                .toCurrency(toCode)
                .originalAmount(amount)
                .convertedAmount(scaledAmount)
                .exchangeRate(1.0)
                .inverseRate(1.0)
                .formula(String.format("%s %s × 1.0 = %s %s",
                        amount.toPlainString(), fromCode,
                        scaledAmount.toPlainString(), toCode))
                .convertedAt(LocalDateTime.now())
                .rateSource("Calcul local (devises identiques)")
                .build();
    }
}
