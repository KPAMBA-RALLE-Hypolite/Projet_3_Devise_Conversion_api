package com.kfokam.currency_api.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

/**
 * Propriétés de configuration du cache des taux de change.
 *
 * <p>Lie les propriétés {@code app.cache.exchange-rates.*}
 * vers des champs Java typés.</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Component
@Getter
@Setter
@Validated
@ConfigurationProperties(prefix = "app.cache.exchange-rates")
public class CacheProperties {

    /**
     * Durée de vie des entrées du cache en minutes.
     * Après expiration, le prochain accès déclenche un appel frais à l'API externe.
     */
    @Min(value = 1, message = "Le TTL du cache doit être d'au moins 1 minute")
    private int ttlMinutes = 30;

    /**
     * Nombre maximum d'entrées dans le cache.
     * Chaque entrée correspond à une devise source (ex: "EUR", "USD").
     */
    @Min(value = 1, message = "La taille maximale du cache doit être d'au moins 1")
    private int maxSize = 100;
}
