package com.kfokam.currency_api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * Conteneur de tous les DTOs de l'API de conversion de devises.
 *
 * @author KFOKAM48
 * @version 1.0
 */
public final class CurrencyDTOs {

    private CurrencyDTOs() {}

    // =========================================================================

    /**
     * DTO de requête pour la conversion de devise.
     * Utilisé pour {@code GET /api/v1/convert} en tant que paramètres de requête.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Paramètres de la conversion de devise")
    public static class ConversionRequest {

        @NotBlank(message = "La devise source est obligatoire")
        @Size(min = 3, max = 3, message = "Le code de devise doit contenir exactement 3 lettres (ex: EUR)")
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "Format invalide — utilisez un code ISO 4217 (ex: EUR, USD, XAF)")
        @Schema(
            description = "Code ISO 4217 de la devise source",
            example = "EUR",
            requiredMode = Schema.RequiredMode.REQUIRED
        )
        private String from;

        @NotBlank(message = "La devise cible est obligatoire")
        @Size(min = 3, max = 3, message = "Le code de devise doit contenir exactement 3 lettres (ex: USD)")
        @Pattern(regexp = "^[A-Za-z]{3}$", message = "Format invalide — utilisez un code ISO 4217 (ex: EUR, USD, XAF)")
        @Schema(
            description = "Code ISO 4217 de la devise cible",
            example = "XAF",
            requiredMode = Schema.RequiredMode.REQUIRED
        )
        private String to;

        @NotNull(message = "Le montant est obligatoire")
        @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à 0")
        @DecimalMax(value = "999999999.99", message = "Le montant ne peut pas dépasser 999 999 999.99")
        @Schema(
            description = "Montant à convertir (doit être positif)",
            example = "100.00",
            requiredMode = Schema.RequiredMode.REQUIRED
        )
        private BigDecimal amount;
    }

    // =========================================================================

    /**
     * DTO de réponse pour une conversion réussie.
     * Contient tous les détails de la conversion pour la transparence.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Résultat détaillé d'une conversion de devise")
    public static class ConversionResponse {

        @Schema(description = "Code ISO de la devise source", example = "EUR")
        private String fromCurrency;

        @Schema(description = "Code ISO de la devise cible", example = "XAF")
        private String toCurrency;

        @Schema(description = "Montant original saisi", example = "100.00")
        private BigDecimal originalAmount;

        @Schema(description = "Montant converti (arrondi à 2 décimales)", example = "65596.00")
        private BigDecimal convertedAmount;

        @Schema(description = "Taux de change appliqué (1 unité source → N unités cible)", example = "655.96")
        private double exchangeRate;

        @Schema(description = "Taux inverse (1 unité cible → N unités source)", example = "0.001525")
        private double inverseRate;

        @Schema(description = "Formule de calcul appliquée", example = "100.00 EUR × 655.96 = 65596.00 XAF")
        private String formula;

        @Schema(description = "Horodatage de la conversion")
        private LocalDateTime convertedAt;

        @Schema(description = "Source des taux de change", example = "ExchangeRate-API (cache 30 min)")
        private String rateSource;
    }

    // =========================================================================

    /**
     * DTO de réponse listant tous les taux de change pour une devise source.
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @Schema(description = "Tous les taux de change pour une devise source donnée")
    public static class RatesResponse {

        @Schema(description = "Code de la devise de base", example = "EUR")
        private String baseCurrency;

        @Schema(description = "Map des taux : code devise → taux",
                example = "{\"USD\": 1.08, \"XAF\": 655.96, \"GBP\": 0.85}")
        private Map<String, Double> rates;

        @Schema(description = "Nombre de devises disponibles", example = "161")
        private int currencyCount;

        @Schema(description = "Horodatage de la récupération des taux")
        private LocalDateTime retrievedAt;
    }

    // =========================================================================

    /**
     * DTO de réponse standard de l'API (succès ou erreur).
     *
     * @param <T> type du champ {@code data}
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonInclude(JsonInclude.Include.NON_NULL)
    @Schema(description = "Réponse standard de l'API")
    public static class ApiResponse<T> {

        @Schema(description = "Succès de l'opération", example = "true")
        private boolean success;

        @Schema(description = "Message descriptif", example = "Conversion effectuée avec succès")
        private String message;

        @Schema(description = "Données de la réponse")
        private T data;

        @Schema(description = "Horodatage de la réponse")
        @Builder.Default
        private LocalDateTime timestamp = LocalDateTime.now();

        /** Réponse de succès avec données. */
        public static <T> ApiResponse<T> success(String message, T data) {
            return ApiResponse.<T>builder()
                    .success(true).message(message).data(data)
                    .timestamp(LocalDateTime.now()).build();
        }

        /** Réponse d'erreur. */
        public static <T> ApiResponse<T> error(String message) {
            return ApiResponse.<T>builder()
                    .success(false).message(message)
                    .timestamp(LocalDateTime.now()).build();
        }
    }
}
