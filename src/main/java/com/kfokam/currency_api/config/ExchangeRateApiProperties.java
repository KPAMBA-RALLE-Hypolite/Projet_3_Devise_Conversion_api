package com.kfokam.currency_api.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Propriétés de configuration typées pour l'API externe ExchangeRate.
 *
 * <p>Utilise {@code @ConfigurationProperties} pour lier les propriétés
 * {@code app.exchange.api.*} depuis {@code application.properties}
 * vers des champs Java fortement typés.</p>
 *
 * <p>Avantages de cette approche professionnelle :</p>
 * <ul>
 *   <li>Validation au démarrage (l'appli refuse de démarrer si mal configurée)</li>
 *   <li>Auto-complétion dans les IDE</li>
 *   <li>Centralisation de toute la configuration externe</li>
 *   <li>Support des variables d'environnement (${EXCHANGE_API_KEY})</li>
 * </ul>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Component
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.exchange.api")
public class ExchangeRateApiProperties {

    /**
     * Clé d'API ExchangeRate-API.
     * Obtenir sur : https://www.exchangerate-api.com
     * Peut être définie via la variable d'environnement {@code EXCHANGE_API_KEY}.
     */
    @NotBlank(message = "La clé API ExchangeRate est obligatoire (app.exchange.api.key)")
    private String key;

    /**
     * URL de base de l'API externe.
     * Exemple : https://v6.exchangerate-api.com/v6
     */
    @NotBlank(message = "L'URL de base de l'API est obligatoire (app.exchange.api.base-url)")
    private String baseUrl;

    /**
     * Timeout de connexion en secondes.
     */
    @Min(value = 1, message = "Le timeout de connexion doit être d'au moins 1 seconde")
    private int connectTimeoutSeconds = 5;

    /**
     * Timeout de lecture en secondes.
     */
    @Min(value = 1, message = "Le timeout de lecture doit être d'au moins 1 seconde")
    private int readTimeoutSeconds = 10;
}
