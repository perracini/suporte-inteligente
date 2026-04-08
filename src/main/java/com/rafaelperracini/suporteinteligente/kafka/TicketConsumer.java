package com.rafaelperracini.suporteinteligente.kafka;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rafaelperracini.suporteinteligente.service.TicketService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class TicketConsumer {

    private static final Logger log = LoggerFactory.getLogger(TicketConsumer.class);

    private final TicketService ticketService;
    private final ObjectMapper objectMapper;

    public TicketConsumer(TicketService ticketService, ObjectMapper objectMapper) {
        this.ticketService = ticketService;
        this.objectMapper = objectMapper;
    }

    @KafkaListener(topics = "tickets", groupId = "suporte-inteligente")
    public void consumir(String mensagem) {
        try {
            JsonNode node = objectMapper.readTree(mensagem);
            String ticketId = node.get("id").asText();
            log.info("Ticket recebido do Kafka: {}", ticketId);
            ticketService.processar(ticketId);
        } catch (Exception e) {
            log.error("Erro ao processar ticket do Kafka: {}", e.getMessage(), e);
        }
    }
}
