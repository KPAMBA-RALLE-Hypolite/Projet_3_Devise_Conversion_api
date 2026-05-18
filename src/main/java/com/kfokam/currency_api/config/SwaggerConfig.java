package com.kfokam.currency_api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Configuration de la documentation OpenAPI (Swagger UI).
 *
 * @author KFOKAM48
 * @version 1.0
 */
@Configuration
public class SwaggerConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(buildInfo())
                .servers(List.of(buildLocalServer()));
    }

    private Info buildInfo() {
        return new Info()
                .title("API de Conversion de Devises")
                .version("1.0.0")
                .description("""
                        ## Description
                        API REST Spring Boot qui convertit des montants entre devises en temps réel.
                        
                        ## Source des taux de change
                        Les taux sont récupérés dynamiquement depuis **[ExchangeRate-API](https://www.exchangerate-api.com)**
                        et mis en cache **30 minutes** pour optimiser les performances et respecter les quotas.
                        
                        ## Devises supportées (exemples)
                        | Code  | Devise                   |
                        |-------|--------------------------|
                        | `EUR` | Euro                     |
                        | `USD` | Dollar américain         |
                        | `XAF` | Franc CFA (BEAC)         |
                        | `GBP` | Livre sterling           |
                        | `JPY` | Yen japonais             |
                        | `CHF` | Franc suisse             |
                        | `CAD` | Dollar canadien          |
                        | `CNY` | Yuan chinois             |
                        
                        > Plus de 160 devises supportées. Voir `GET /api/v1/currencies/{code}/rates`.
                        
                        ## Gestion des erreurs
                        | Code HTTP | Situation                              |
                        |-----------|----------------------------------------|
                        | `200`     | Conversion réussie                     |
                        | `400`     | Paramètres invalides (montant négatif) |
                        | `404`     | Devise source ou cible inconnue        |
                        | `503`     | API externe indisponible               |
                        | `504`     | Timeout de l'API externe               |
                        """)
                .contact(new Contact()
                        .name("KFOKAM48")
                        .email("contact@kfokam48.dev")
                        .url("https://github.com/kfokam48"))
                .license(new License()
                        .name("MIT License")
                        .url("https://opensource.org/licenses/MIT"));
    }

    private Server buildLocalServer() {
        Server server = new Server();
        server.setUrl("http://localhost:8080");
        server.setDescription("Serveur de développement local");
        return server;
    }
}
