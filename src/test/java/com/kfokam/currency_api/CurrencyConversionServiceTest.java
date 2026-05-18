package com.kfokam.currency_api;

import com.kfokam.currency_api.client.ExchangeRateClient;
import com.kfokam.currency_api.dto.CurrencyDTOs.*;
import com.kfokam.currency_api.exception.CurrencyExceptions.CurrencyNotFoundException;
import com.kfokam.currency_api.service.CurrencyConversionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Map;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Tests unitaires pour {@link CurrencyConversionService}.
 *
 * <p>Le {@link ExchangeRateClient} est mocké pour isoler la logique métier
 * de la dépendance réseau vers l'API externe.</p>
 *
 * @author KFOKAM48
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("Tests unitaires — CurrencyConversionService")
class CurrencyConversionServiceTest {

    @Mock
    private ExchangeRateClient exchangeRateClient;

    @InjectMocks
    private CurrencyConversionService conversionService;

    /** Taux de change EUR → autres devises (données de test) */
    private Map<String, Double> ratesEUR;

    @BeforeEach
    void setUp() {
        ratesEUR = Map.of(
                "EUR", 1.0,
                "USD", 1.08,
                "XAF", 655.96,
                "GBP", 0.856,
                "JPY", 162.34,
                "CHF", 0.942
        );
    }

    // =========================================================================
    //  Tests de conversion réussie
    // =========================================================================

    @Nested
    @DisplayName("Conversions réussies")
    class ConversionsReussies {

        @Test
        @DisplayName("EUR → XAF : 100 EUR doit donner 65596.00 XAF")
        void convert_EurVersXaf_doitRetournerMontantCorrect() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);
            ConversionRequest request = ConversionRequest.builder()
                    .from("EUR").to("XAF").amount(new BigDecimal("100.00")).build();

            // WHEN
            ConversionResponse result = conversionService.convert(request);

            // THEN
            assertThat(result).isNotNull();
            assertThat(result.getFromCurrency()).isEqualTo("EUR");
            assertThat(result.getToCurrency()).isEqualTo("XAF");
            assertThat(result.getOriginalAmount()).isEqualByComparingTo("100.00");
            assertThat(result.getConvertedAmount()).isEqualByComparingTo("65596.00");
            assertThat(result.getExchangeRate()).isEqualTo(655.96);
            assertThat(result.getFormula()).contains("EUR").contains("XAF").contains("655.96");
            assertThat(result.getConvertedAt()).isNotNull();
            verify(exchangeRateClient, times(1)).fetchRates("EUR");
        }

        @Test
        @DisplayName("EUR → USD : 1000 EUR doit donner 1080.00 USD")
        void convert_EurVersUsd_doitCalculerCorrectement() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);
            ConversionRequest request = ConversionRequest.builder()
                    .from("EUR").to("USD").amount(new BigDecimal("1000.00")).build();

            // WHEN
            ConversionResponse result = conversionService.convert(request);

            // THEN
            assertThat(result.getConvertedAmount()).isEqualByComparingTo("1080.00");
            assertThat(result.getExchangeRate()).isEqualTo(1.08);
        }

        @Test
        @DisplayName("Codes en minuscules doivent être normalisés (eur → EUR)")
        void convert_codeMinuscules_doitEtreNormalise() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);
            ConversionRequest request = ConversionRequest.builder()
                    .from("eur").to("xaf").amount(new BigDecimal("50.00")).build();

            // WHEN
            ConversionResponse result = conversionService.convert(request);

            // THEN — les codes doivent être normalisés en majuscules
            assertThat(result.getFromCurrency()).isEqualTo("EUR");
            assertThat(result.getToCurrency()).isEqualTo("XAF");
            // L'appel au client doit utiliser le code normalisé
            verify(exchangeRateClient).fetchRates("EUR");
        }

        @Test
        @DisplayName("Même devise (EUR → EUR) : taux = 1.0, pas d'appel API externe")
        void convert_memeDevise_doitRetournerMontantIdentique() {
            // GIVEN
            ConversionRequest request = ConversionRequest.builder()
                    .from("EUR").to("EUR").amount(new BigDecimal("250.00")).build();

            // WHEN
            ConversionResponse result = conversionService.convert(request);

            // THEN
            assertThat(result.getConvertedAmount()).isEqualByComparingTo("250.00");
            assertThat(result.getExchangeRate()).isEqualTo(1.0);
            assertThat(result.getInverseRate()).isEqualTo(1.0);
            // PAS d'appel à l'API externe pour une conversion identique
            verify(exchangeRateClient, never()).fetchRates(any());
        }

        @Test
        @DisplayName("Taux inverse doit être calculé correctement (1/taux)")
        void convert_tauxInverse_doitEtreCalculeCorrectement() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);
            ConversionRequest request = ConversionRequest.builder()
                    .from("EUR").to("USD").amount(new BigDecimal("1")).build();

            // WHEN
            ConversionResponse result = conversionService.convert(request);

            // THEN — taux inverse de 1.08 = 0.925926 (arrondi 6 décimales)
            assertThat(result.getInverseRate()).isLessThan(1.0);
            assertThat(result.getInverseRate()).isGreaterThan(0.9);
        }
    }

    // =========================================================================
    //  Tests de gestion d'erreurs
    // =========================================================================

    @Nested
    @DisplayName("Gestion des erreurs")
    class GestionErreurs {

        @Test
        @DisplayName("Devise cible inconnue → doit lever CurrencyNotFoundException")
        void convert_deviseCibleInconnue_doitLeverException() {
            // GIVEN — les taux EUR ne contiennent pas "XYZ"
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);
            ConversionRequest request = ConversionRequest.builder()
                    .from("EUR").to("XYZ").amount(new BigDecimal("100")).build();

            // WHEN / THEN
            assertThatThrownBy(() -> conversionService.convert(request))
                    .isInstanceOf(CurrencyNotFoundException.class)
                    .hasMessageContaining("XYZ");
        }

        @Test
        @DisplayName("Devise source inconnue → le client doit lever CurrencyNotFoundException")
        void convert_deviseSourceInconnue_clientDoitLeverException() {
            // GIVEN — le client est configuré pour lever une exception
            when(exchangeRateClient.fetchRates("ZZZ"))
                    .thenThrow(new CurrencyNotFoundException("ZZZ"));
            ConversionRequest request = ConversionRequest.builder()
                    .from("ZZZ").to("EUR").amount(new BigDecimal("100")).build();

            // WHEN / THEN
            assertThatThrownBy(() -> conversionService.convert(request))
                    .isInstanceOf(CurrencyNotFoundException.class)
                    .hasMessageContaining("ZZZ");
        }
    }

    // =========================================================================
    //  Tests de getRates
    // =========================================================================

    @Nested
    @DisplayName("getRates — Récupération des taux")
    class GetRatesTests {

        @Test
        @DisplayName("getRates('EUR') → doit retourner la liste complète des taux")
        void getRates_doitRetournerTousLesTaux() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);

            // WHEN
            RatesResponse result = conversionService.getRates("EUR");

            // THEN
            assertThat(result).isNotNull();
            assertThat(result.getBaseCurrency()).isEqualTo("EUR");
            assertThat(result.getRates()).containsKey("USD").containsKey("XAF");
            assertThat(result.getCurrencyCount()).isEqualTo(ratesEUR.size());
            assertThat(result.getRetrievedAt()).isNotNull();
        }

        @Test
        @DisplayName("getRates doit normaliser le code en majuscules")
        void getRates_doitNormaliserLeCode() {
            // GIVEN
            when(exchangeRateClient.fetchRates("EUR")).thenReturn(ratesEUR);

            // WHEN
            RatesResponse result = conversionService.getRates("eur");

            // THEN
            assertThat(result.getBaseCurrency()).isEqualTo("EUR");
            verify(exchangeRateClient).fetchRates("EUR");
        }
    }
}
