package com.kfokam.currency_api.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Exceptions métier pour l'API de conversion de devises.
 *
 * <p>Chaque exception correspond à un scénario d'erreur précis
 * et retourne le code HTTP approprié.</p>
 *
 * @author KFOKAM48
 * @version 1.0
 */
public final class CurrencyExceptions {

    private CurrencyExceptions() {}

    // =========================================================================

    /**
     * Levée quand un code de devise est inconnu de l'API externe.
     * → HTTP 404 Not Found
     *
     * <p>Exemple : l'utilisateur saisit "XYZ" qui n'est pas une devise valide.</p>
     */
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public static class CurrencyNotFoundException extends RuntimeException {

        private final String currencyCode;

        public CurrencyNotFoundException(String currencyCode) {
            super(String.format(
                "Devise '%s' inconnue ou non supportée. " +
                "Consultez GET /api/v1/currencies pour la liste des devises valides.",
                currencyCode.toUpperCase()
            ));
            this.currencyCode = currencyCode;
        }

        public String getCurrencyCode() {
            return currencyCode;
        }
    }

    // =========================================================================

    /**
     * Levée quand l'API externe ExchangeRate est indisponible ou retourne une erreur.
     * → HTTP 503 Service Unavailable
     *
     * <p>Exemples : API down, problème réseau, quota dépassé.</p>
     */
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public static class ExternalApiUnavailableException extends RuntimeException {

        public ExternalApiUnavailableException(String reason) {
            super("Le service de taux de change est temporairement indisponible : " + reason);
        }

        public ExternalApiUnavailableException(String reason, Throwable cause) {
            super("Le service de taux de change est temporairement indisponible : " + reason, cause);
        }
    }

    // =========================================================================

    /**
     * Levée quand l'appel à l'API externe dépasse le timeout configuré.
     * → HTTP 504 Gateway Timeout
     */
    @ResponseStatus(HttpStatus.GATEWAY_TIMEOUT)
    public static class ExternalApiTimeoutException extends RuntimeException {

        public ExternalApiTimeoutException(int timeoutSeconds) {
            super(String.format(
                "L'API externe n'a pas répondu dans le délai imparti (%d secondes). " +
                "Veuillez réessayer dans quelques instants.",
                timeoutSeconds
            ));
        }
    }

    // =========================================================================

    /**
     * Levée quand la clé API est invalide ou le quota mensuel est dépassé.
     * → HTTP 503 Service Unavailable
     */
    @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE)
    public static class ApiKeyException extends RuntimeException {

        public ApiKeyException(String errorType) {
            super(String.format(
                "Problème de configuration de l'API de change (type: %s). " +
                "Vérifiez la clé API dans application.properties.",
                errorType
            ));
        }
    }
}
