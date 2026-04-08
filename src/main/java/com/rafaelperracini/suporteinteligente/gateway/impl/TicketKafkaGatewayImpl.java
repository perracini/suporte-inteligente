package com.rafaelperracini.suporteinteligente.gateway.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import com.rafaelperracini.suporteinteligente.gateway.TicketKafkaGateway;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

import java.util.Map;

@Component
public class TicketKafkaGatewayImpl implements TicketKafkaGateway {

    private static final Logger log = LoggerFactory.getLogger(TicketKafkaGatewayImpl.class);
    private static final String TOPICO_TICKETS = "tickets";
    private static final String TOPICO_ANALISADOS = "tickets-analisados";

    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;

    public TicketKafkaGatewayImpl(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void publicarTicket(TicketEntity ticket) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "id", ticket.getId(),
                    "cliente", ticket.getCliente(),
                    "email", ticket.getEmail(),
                    "assunto", ticket.getAssunto(),
                    "descricao", ticket.getDescricao()
            ));
            kafkaTemplate.send(TOPICO_TICKETS, ticket.getId(), json);
            log.info("Ticket publicado no topico '{}': {}", TOPICO_TICKETS, ticket.getId());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Erro ao serializar ticket: " + e.getMessage(), e);
        }
    }

    @Override
    public void publicarTicketAnalisado(TicketEntity ticket) {
        try {
            String json = objectMapper.writeValueAsString(Map.of(
                    "id", ticket.getId(),
                    "cliente", ticket.getCliente(),
                    "assunto", ticket.getAssunto(),
                    "urgencia", ticket.getUrgencia() != null ? ticket.getUrgencia() : "INDEFINIDA",
                    "categoria", ticket.getCategoria() != null ? ticket.getCategoria() : "INDEFINIDA",
                    "sugestaoResposta", ticket.getSugestaoResposta() != null ? ticket.getSugestaoResposta() : "",
                    "status", ticket.getStatus().name()
            ));
            kafkaTemplate.send(TOPICO_ANALISADOS, ticket.getId(), json);
            log.info("Ticket analisado publicado no topico '{}': {}", TOPICO_ANALISADOS, ticket.getId());
        } catch (JsonProcessingException e) {
            throw new RuntimeException("Erro ao serializar ticket analisado: " + e.getMessage(), e);
        }
    }
}
