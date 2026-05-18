package com.kfokam.currency_api.controller;

import com.kfokam.currency_api.dto.CurrencyDTOs.*;
import com.kfokam.currency_api.service.CurrencyConversionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.ExampleObject;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;

/**
 * Contrôleur REST exposant les endpoints de conversion de devises.
 *
 * <p>Base URL : {@code /api/v1}</p>
 *
 * <p>Endpoints :</p>
 * <ul>
 *   <li>{@code GET /api/v1/convert}              — Convertir un montant</li>
 *   <li>{@code GET /api/v1/currencies/{code}/rates} — Tous les taux pour une devise</li>
 * </ul>
 *
 * <p>{@code @Validated} active la validation des {@code @RequestParam}
 * avec les annotations Bean Validation (@NotBlank, @Pattern, etc.).</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
@Validated  // Indispensable pour valider les @RequestParam avec Bean Validation
@Tag(
    name = "Conversion de Devises",
    description = "Conversion de montants entre devises en temps réel via ExchangeRate-API"
)
public class CurrencyController {

    private final CurrencyConversionService conversionService;

    // =========================================================================
    //  GET /api/v1/convert — Convertir un montant
    // =========================================================================

    /**
     * Convertit un montant d'une devise source vers une devise cible.
     *
     * <p>Les taux de change sont récupérés en temps réel depuis ExchangeRate-API
     * et mis en cache 30 minutes.</p>
     *
     * @param from   code ISO 4217 de la devise source (ex: EUR)
     * @param to     code ISO 4217 de la devise cible (ex: XAF)
     * @param amount montant à convertir (doit être positif)
     * @return la réponse détaillée avec montant converti, taux et formule
     */
    @GetMapping("/convert")
    @Operation(
        summary = "Convertir un montant entre deux devises",
        description = """
            Convertit un montant d'une devise source vers une devise cible.
            
            **Les taux sont récupérés dynamiquement** depuis ExchangeRate-API et
            mis en cache 30 minutes pour optimiser les performances.
            
            **Exemples de codes ISO 4217 :**
            `EUR` (Euro), `USD` (Dollar US), `XAF` (Franc CFA), `GBP` (Livre sterling),
            `JPY` (Yen), `CHF` (Franc suisse), `NGN` (Naira nigérian)
            """
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Conversion effectuée avec succès",
            content = @Content(
                schema = @Schema(implementation = ConversionResponse.class),
                examples = {
                    @ExampleObject(
                        name = "EUR → XAF",
                        summary = "100 Euros en Francs CFA",
                        value = """
                            {
                              "success": true,
                              "message": "Conversion effectuée avec succès",
                              "data": {
                                "fromCurrency": "EUR",
                                "toCurrency": "XAF",
                                "originalAmount": 100.00,
                                "convertedAmount": 65596.00,
                                "exchangeRate": 655.96,
                                "inverseRate": 0.001525,
                                "formula": "100.00 EUR × 655.96 = 65596.00 XAF",
                                "convertedAt": "2024-01-15T10:30:00",
                                "rateSource": "ExchangeRate-API (cache 30 min)"
                              }
                            }
                            """
                    ),
                    @ExampleObject(
                        name = "USD → EUR",
                        summary = "1000 Dollars en Euros",
                        value = """
                            {
                              "success": true,
                              "message": "Conversion effectuée avec succès",
                              "data": {
                                "fromCurrency": "USD",
                                "toCurrency": "EUR",
                                "originalAmount": 1000.00,
                                "convertedAmount": 925.93,
                                "exchangeRate": 0.925926,
                                "inverseRate": 1.080000,
                                "formula": "1000.00 USD × 0.925926 = 925.93 EUR",
                                "convertedAt": "2024-01-15T10:30:00",
                                "rateSource": "ExchangeRate-API (cache 30 min)"
                              }
                            }
                            """
                    )
                }
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "400",
            description = "Paramètres invalides (montant négatif, code de devise mal formaté)"
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "Devise source ou cible inconnue de l'API de change"
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "503",
            description = "API de taux de change externe indisponible"
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "504",
            description = "Timeout — l'API externe n'a pas répondu à temps"
        )
    })
    public ResponseEntity<ApiResponse<ConversionResponse>> convert(

            @Parameter(
                description = "Code ISO 4217 de la devise source (3 lettres)",
                example = "EUR",
                required = true
            )
            @RequestParam
            @NotBlank(message = "La devise source est obligatoire")
            @Pattern(regexp = "^[A-Za-z]{3}$",
                     message = "Format invalide — code ISO 4217 attendu (ex: EUR, USD, XAF)")
            String from,

            @Parameter(
                description = "Code ISO 4217 de la devise cible (3 lettres)",
                example = "XAF",
                required = true
            )
            @RequestParam
            @NotBlank(message = "La devise cible est obligatoire")
            @Pattern(regexp = "^[A-Za-z]{3}$",
                     message = "Format invalide — code ISO 4217 attendu (ex: EUR, USD, XAF)")
            String to,

            @Parameter(
                description = "Montant à convertir (doit être positif, max 999 999 999.99)",
                example = "100.00",
                required = true
            )
            @RequestParam
            @NotNull(message = "Le montant est obligatoire")
            @DecimalMin(value = "0.01", message = "Le montant doit être supérieur à 0")
            @DecimalMax(value = "999999999.99", message = "Le montant ne peut pas dépasser 999 999 999.99")
            BigDecimal amount
    ) {

        log.info("GET /api/v1/convert — {} {} → {}", amount, from.toUpperCase(), to.toUpperCase());

        ConversionRequest request = ConversionRequest.builder()
                .from(from).to(to).amount(amount).build();

        ConversionResponse result = conversionService.convert(request);

        return ResponseEntity.ok(ApiResponse.success("Conversion effectuée avec succès", result));
    }

    // =========================================================================
    //  GET /api/v1/currencies/{code}/rates — Tous les taux pour une devise
    // =========================================================================

    /**
     * Retourne tous les taux de change disponibles pour une devise source.
     *
     * <p>Utile pour construire un sélecteur de devises cibles ou afficher
     * un tableau de taux en temps réel.</p>
     *
     * @param code code ISO 4217 de la devise de base (ex: EUR)
     * @return tous les taux disponibles (plus de 160 devises)
     */
    @GetMapping("/currencies/{code}/rates")
    @Operation(
        summary = "Obtenir tous les taux de change pour une devise",
        description = """
            Retourne tous les taux de change disponibles pour une devise source donnée.
            
            Plus de **160 devises** sont disponibles.
            Les taux sont mis en cache 30 minutes.
            """
    )
    @ApiResponses(value = {
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "200",
            description = "Taux de change récupérés avec succès",
            content = @Content(
                examples = @ExampleObject(
                    name = "Taux EUR",
                    value = """
                        {
                          "success": true,
                          "message": "Taux de change récupérés pour EUR (161 devises)",
                          "data": {
                            "baseCurrency": "EUR",
                            "rates": {
                              "USD": 1.08,
                              "GBP": 0.856,
                              "XAF": 655.96,
                              "JPY": 162.34,
                              "CHF": 0.942,
                              "...": "..."
                            },
                            "currencyCount": 161,
                            "retrievedAt": "2024-01-15T10:30:00"
                          }
                        }
                        """
                )
            )
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "404",
            description = "Devise inconnue"
        ),
        @io.swagger.v3.oas.annotations.responses.ApiResponse(
            responseCode = "503",
            description = "API externe indisponible"
        )
    })
    public ResponseEntity<ApiResponse<RatesResponse>> getRates(

            @Parameter(
                description = "Code ISO 4217 de la devise de base",
                example = "EUR",
                required = true
            )
            @PathVariable
            @Pattern(regexp = "^[A-Za-z]{3}$",
                     message = "Format invalide — code ISO 4217 attendu (ex: EUR)")
            String code
    ) {
        log.info("GET /api/v1/currencies/{}/rates", code.toUpperCase());

        RatesResponse rates = conversionService.getRates(code);

        String message = String.format(
                "Taux de change récupérés pour %s (%d devises)",
                rates.getBaseCurrency(), rates.getCurrencyCount()
        );

        return ResponseEntity.ok(ApiResponse.success(message, rates));
    }
}
