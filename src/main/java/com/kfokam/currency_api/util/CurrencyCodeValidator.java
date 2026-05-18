package com.kfokam.currency_api.util;

import lombok.experimental.UtilityClass;

import java.util.Set;

/**
 * Utilitaire de validation et normalisation des codes de devises ISO 4217.
 *
 * <p>Cette classe fournit une liste de référence des codes de devises
 * les plus courants pour une validation locale rapide, avant même
 * d'appeler l'API externe.</p>
 *
 * <p>La validation en deux étapes est plus efficace :</p>
 * <ol>
 *   <li>Validation locale immédiate (format ISO 4217, majuscules)</li>
 *   <li>Si format OK → appel à l'API externe (validation fonctionnelle)</li>
 * </ol>
 *
 * @author KFOKAM48
 * @version 1.0
 */
@UtilityClass
public class CurrencyCodeValidator {

    /**
     * Normalise un code de devise en majuscules et sans espaces.
     *
     * @param code le code brut saisi par l'utilisateur (ex: "eur", " USD ")
     * @return le code normalisé (ex: "EUR", "USD")
     */
    public static String normalize(String code) {
        if (code == null) return null;
        return code.trim().toUpperCase();
    }

    /**
     * Valide le format d'un code de devise (3 lettres, format ISO 4217).
     *
     * <p>Cette validation est purement syntaxique — elle ne confirme pas
     * que la devise est supportée par l'API externe.</p>
     *
     * @param code le code à valider
     * @return true si le format est valide (3 lettres alphabétiques)
     */
    public static boolean isValidFormat(String code) {
        if (code == null || code.isBlank()) return false;
        return code.trim().matches("^[A-Za-z]{3}$");
    }

    /**
      * Vérifie si deux codes de devise sont identiques (après normalisation).
      *
      * <p>Utile pour détecter les conversions EUR → EUR inutiles.</p>
      *
      * @param from code source
      * @param to   code cible
      * @return true si les deux codes représentent la même devise
      */
    public static boolean areSameCurrency(String from, String to) {
        if (from == null || to == null) {
            return false;
        }
        return normalize(from).equals(normalize(to));
    }

    /**
     * Ensemble des devises africaines couramment supportées.
     * Affiché dans la documentation Swagger à titre informatif.
     */
    public static final Set<String> AFRICAN_CURRENCIES = Set.of(
            "XAF",  // Franc CFA BEAC (Cameroun, Congo, Gabon...)
            "XOF",  // Franc CFA BCEAO (Sénégal, Côte d'Ivoire...)
            "NGN",  // Naira nigérian
            "ZAR",  // Rand sud-africain
            "EGP",  // Livre égyptienne
            "KES",  // Shilling kenyan
            "GHS",  // Cedi ghanéen
            "MAD",  // Dirham marocain
            "TZS",  // Shilling tanzanien
            "ETB",  // Birr éthiopien
            "DZD",  // Dinar algérien
            "UGX"   // Shilling ougandais
    );

    /**
     * Ensemble des devises mondiales les plus échangées.
     */
    public static final Set<String> MAJOR_CURRENCIES = Set.of(
            "USD", "EUR", "GBP", "JPY", "CHF", "CAD", "AUD", "NZD",
            "CNY", "HKD", "SGD", "SEK", "NOK", "DKK", "MXN", "INR",
            "BRL", "RUB", "KRW", "TRY"
    );
}
