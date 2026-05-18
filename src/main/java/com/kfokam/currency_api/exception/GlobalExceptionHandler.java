package com.kfokam.currency_api.exception;

import com.kfokam.currency_api.dto.CurrencyDTOs.ApiResponse;
import com.kfokam.currency_api.exception.CurrencyExceptions.*;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.util.HashMap;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Gestionnaire global d'exceptions — point unique de traitement des erreurs.
 *
 * <p>Chaque handler :</p>
 * <ol>
 *   <li>Logue l'erreur avec le niveau approprié</li>
 *   <li>Retourne une réponse JSON structurée et cohérente</li>
 *   <li>Masque les détails techniques sensibles au client</li>
 * </ol>
 *
 * <p>Mapping des exceptions → HTTP status :</p>
 * <ul>
 *   <li>{@link CurrencyNotFoundException}          → 404 Not Found</li>
 *   <li>{@link ExternalApiUnavailableException}    → 503 Service Unavailable</li>
 *   <li>{@link ExternalApiTimeoutException}        → 504 Gateway Timeout</li>
 *   <li>{@link ApiKeyException}                    → 503 Service Unavailable</li>
 *   <li>{@link ConstraintViolationException}       → 400 Bad Request</li>
 *   <li>{@link MethodArgumentNotValidException}    → 400 Bad Request</li>
 *   <li>{@link MissingServletRequestParameterException} → 400 Bad Request</li>
 *   <li>{@link MethodArgumentTypeMismatchException} → 400 Bad Request</li>
 *   <li>{@link Exception}                          → 500 Internal Server Error</li>
 * </ul>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    // =========================================================================
    //  Erreurs métier spécifiques
    // =========================================================================

    /**
     * 404 — Devise inconnue ou non supportée.
     */
    @ExceptionHandler(CurrencyNotFoundException.class)
    public ResponseEntity<ApiResponse<Void>> handleCurrencyNotFound(CurrencyNotFoundException ex) {
        log.warn("Devise introuvable : code='{}'", ex.getCurrencyCode());
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * 503 — API externe de taux de change indisponible.
     */
    @ExceptionHandler(ExternalApiUnavailableException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiUnavailable(ExternalApiUnavailableException ex) {
        log.error("API externe indisponible : {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * 504 — Timeout de l'API externe.
     */
    @ExceptionHandler(ExternalApiTimeoutException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiTimeout(ExternalApiTimeoutException ex) {
        log.error("Timeout API externe : {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.GATEWAY_TIMEOUT)
                .body(ApiResponse.error(ex.getMessage()));
    }

    /**
     * 503 — Problème de clé API ou quota dépassé.
     */
    @ExceptionHandler(ApiKeyException.class)
    public ResponseEntity<ApiResponse<Void>> handleApiKeyException(ApiKeyException ex) {
        log.error("Erreur de clé API : {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(ApiResponse.error(ex.getMessage()));
    }

    // =========================================================================
    //  Erreurs de validation
    // =========================================================================

    /**
     * 400 — Violations de contraintes sur les paramètres de requête (@RequestParam).
     */
    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleConstraintViolation(
            ConstraintViolationException ex) {

        Map<String, String> erreurs = ex.getConstraintViolations().stream()
                .collect(Collectors.toMap(
                        // Extraire le nom du paramètre
                        v -> {
                            String path = v.getPropertyPath().toString();
                            return path.contains(".") ? path.substring(path.lastIndexOf('.') + 1) : path;
                        },
                        ConstraintViolation::getMessage,
                        // En cas de doublon, conserver le premier message
                        (msg1, msg2) -> msg1
                ));

        log.warn("Violation de contrainte : {}", erreurs);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.<Map<String, String>>builder()
                        .success(false)
                        .message("Paramètres invalides.")
                        .data(erreurs)
                        .build());
    }

    /**
     * 400 — Erreurs de validation sur le corps de la requête (@RequestBody).
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiResponse<Map<String, String>>> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex) {

        Map<String, String> erreurs = new HashMap<>();
        for (FieldError fe : ex.getBindingResult().getFieldErrors()) {
            erreurs.put(fe.getField(), fe.getDefaultMessage());
        }

        log.warn("Validation échouée : {}", erreurs);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.<Map<String, String>>builder()
                        .success(false)
                        .message("Données invalides.")
                        .data(erreurs)
                        .build());
    }

    /**
     * 400 — Paramètre de requête manquant.
     */
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiResponse<Void>> handleMissingParam(
            MissingServletRequestParameterException ex) {

        String message = String.format(
                "Paramètre obligatoire manquant : '%s' (type attendu : %s)",
                ex.getParameterName(), ex.getParameterType()
        );
        log.warn("Paramètre manquant : {}", message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(message));
    }

    /**
     * 400 — Type de paramètre incorrect (ex: "abc" au lieu d'un nombre).
     */
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiResponse<Void>> handleTypeMismatch(
            MethodArgumentTypeMismatchException ex) {

        String expectedType = ex.getRequiredType() != null
                ? ex.getRequiredType().getSimpleName() : "inconnu";
        String message = String.format(
                "Valeur '%s' invalide pour le paramètre '%s' — type attendu : %s",
                ex.getValue(), ex.getName(), expectedType
        );
        log.warn("Type de paramètre incorrect : {}", message);
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(ApiResponse.error(message));
    }

    // =========================================================================
    //  Erreur générique (filet de sécurité)
    // =========================================================================

    /**
     * 500 — Erreur interne non prévue.
     * Logue le stacktrace complet, retourne un message générique au client.
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiResponse<Void>> handleUnexpected(Exception ex) {
        log.error("Erreur interne inattendue", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ApiResponse.error(
                        "Une erreur interne s'est produite. Veuillez réessayer ou contacter le support."
                ));
    }
}
