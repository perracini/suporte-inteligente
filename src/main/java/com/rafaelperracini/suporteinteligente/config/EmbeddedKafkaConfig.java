package com.rafaelperracini.suporteinteligente.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.EmbeddedKafkaZKBroker;

@Configuration
public class EmbeddedKafkaConfig {

    private static final Logger log = LoggerFactory.getLogger(EmbeddedKafkaConfig.class);

    @Bean(initMethod = "afterPropertiesSet", destroyMethod = "destroy")
    public EmbeddedKafkaBroker embeddedKafkaBroker() {
        log.info("Iniciando Kafka embutido na porta 9092...");
        EmbeddedKafkaBroker broker = new EmbeddedKafkaZKBroker(1, true, "tickets", "tickets-analisados")
                .kafkaPorts(9092)
                .brokerListProperty("spring.kafka.bootstrap-servers");
        log.info("Kafka embutido configurado com topicos: tickets, tickets-analisados");
        return broker;
    }
}
