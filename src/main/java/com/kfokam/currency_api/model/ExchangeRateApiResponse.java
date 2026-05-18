package com.kfokam.currency_api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

/**
 * Modèle représentant la réponse JSON brute de l'API ExchangeRate-API v6.
 *
 * <h2>Format de la réponse JSON (succès)</h2>
 * <pre>
 * {
 *   "result": "success",
 *   "base_code": "EUR",
 *   "conversion_rates": {
 *     "USD": 1.08,
 *     "GBP": 0.85,
 *     "XAF": 655.96,
 *     "JPY": 162.34,
 *     ...
 *   }
 * }
 * </pre>
 *
 * <h2>Format en cas d'erreur</h2>
 * <pre>
 * {
 *   "result": "error",
 *   "error-type": "unsupported-code"
 * }
 * </pre>
 *
 * <p>{@code @JsonIgnoreProperties(ignoreUnknown = true)} : ignore les champs
 * supplémentaires de l'API externe qui ne nous intéressent pas.</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class ExchangeRateApiResponse {

    /**
     * Résultat de l'appel : {@code "success"} ou {@code "error"}.
     */
    @JsonProperty("result")
    private String result;

    /**
     * Code de la devise source (ex: {@code "EUR"}).
     */
    @JsonProperty("base_code")
    private String baseCode;

    /**
     * Map des taux de change : code devise → taux par rapport à la devise source.
     * Exemple : {@code {"USD": 1.08, "GBP": 0.85, "XAF": 655.96}}
     */
    @JsonProperty("conversion_rates")
    private Map<String, Double> conversionRates;

    /**
     * Type d'erreur retourné par l'API en cas d'échec.
     * Exemples : {@code "unsupported-code"}, {@code "invalid-key"}, {@code "quota-reached"}
     */
    @JsonProperty("error-type")
    private String errorType;

    // =====================================================================
    //  Méthodes utilitaires
    // =====================================================================

    /**
     * Vérifie si l'appel à l'API externe a réussi.
     *
     * @return true si {@code result == "success"}
     */
    public boolean isSuccess() {
        return "success".equalsIgnoreCase(result);
    }

    /**
     * Vérifie si le code de devise cible est présent dans les taux.
     *
     * @param targetCode le code de devise à chercher
     * @return true si la devise cible est supportée
     */
    public boolean containsRate(String targetCode) {
        return conversionRates != null && conversionRates.containsKey(targetCode.toUpperCase());
    }

    /**
      * Retourne le taux de change vers une devise cible.
      *
      * @param targetCode le code de la devise cible
      * @return le taux de change, ou 0.0 si non trouvé
      */
    public double getRate(String targetCode) {
        if (conversionRates == null) {
            return 0.0;
        }
        return conversionRates.getOrDefault(targetCode.toUpperCase(), 0.0);
    }
}
