package com.kfokam.currency_api.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * Configuration du cache applicatif Caffeine.
 *
 * <h2>Pourquoi mettre en cache les taux de change ?</h2>
 * <ul>
 *   <li>L'API ExchangeRate gratuite limite à ~1500 requêtes/mois</li>
 *   <li>Les taux ne changent pas à la seconde — 30 min est un bon compromis</li>
 *   <li>Latence réduite : réponse immédiate sans appel réseau</li>
 *   <li>Résilience : le cache peut servir les données même si l'API externe est lente</li>
 * </ul>
 *
 * <h2>Stratégie de cache</h2>
 * <p>Chaque clé de cache correspond à une devise source (ex: {@code "EUR"}).
 * La valeur associée est la map complète des taux vers toutes les devises cibles.</p>
 *
 * <p>Exemple : clé {@code "EUR"} → {@code {USD: 1.08, GBP: 0.85, XAF: 655.96, ...}}</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@Configuration
@EnableCaching                  // Active le support du cache Spring
@RequiredArgsConstructor
public class CacheConfig {

    /** Nom du cache des taux de change — référencé dans les annotations @Cacheable. */
    public static final String EXCHANGE_RATES_CACHE = "exchangeRates";

    private final com.kfokam.currency_api.config.CacheProperties cacheProperties;

    /**
     * Configure et enregistre le CacheManager Caffeine.
     *
     * <p>Paramètres Caffeine configurés :</p>
     * <ul>
     *   <li>{@code expireAfterWrite} : expiration N minutes après l'écriture</li>
     *   <li>{@code maximumSize} : limite le nombre d'entrées en mémoire</li>
     *   <li>{@code recordStats} : active les métriques (hit rate, miss rate, etc.)</li>
     * </ul>
     *
     * @return le CacheManager configuré avec Caffeine
     */
    @Bean
    public CacheManager cacheManager() {
        CaffeineCacheManager manager = new CaffeineCacheManager(EXCHANGE_RATES_CACHE);

        manager.setCaffeine(Caffeine.newBuilder()
                // Expiration après écriture (ex: 30 minutes)
                .expireAfterWrite(cacheProperties.getTtlMinutes(), TimeUnit.MINUTES)
                // Nombre max d'entrées (évite les fuites mémoire)
                .maximumSize(cacheProperties.getMaxSize())
                // Active les métriques de cache (loggées via removalListener)
                .recordStats()
                // Log quand une entrée est évincée du cache
                .removalListener((key, value, cause) ->
                        log.debug("Cache '{}' éviction → clé : '{}', cause : {}",
                                EXCHANGE_RATES_CACHE, key, cause))
        );

        log.info("Cache '{}' configuré — TTL: {} min, maxSize: {}",
                EXCHANGE_RATES_CACHE,
                cacheProperties.getTtlMinutes(),
                cacheProperties.getMaxSize());

        return manager;
    }
}
