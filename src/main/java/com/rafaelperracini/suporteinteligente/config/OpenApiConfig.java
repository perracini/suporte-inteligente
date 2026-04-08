package com.rafaelperracini.suporteinteligente.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI customOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Suporte Inteligente API")
                        .version("1.0.0")
                        .description("Pipeline inteligente de analise de tickets de suporte com IA. " +
                                "Recebe tickets via REST, processa assincronamente via Kafka, " +
                                "e utiliza IA local (Ollama/Llama 3.2) para classificar urgencia, " +
                                "categorizar e sugerir respostas.")
                        .contact(new Contact()
                                .name("Rafael Perracini")
                                .url("https://github.com/perracini")));
    }
}
