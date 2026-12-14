package com.davidsonaguiar.orderservice.api.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI tmf681OpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("TMF681 - Communication Management API")
                        .version("v4.0.0")
                        .description("""
                                Plataforma orientada a eventos para gerenciamento e disparo assíncrono \
                                de comunicações (E-mail e SMS) aderente à especificação aberta TMForum TMF681.
                                """)
                        .contact(new Contact()
                                .name("Davidson Rogério de Aguiar"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8080")
                                .description("Ambiente Local / Docker Compose")
                ));
    }
}