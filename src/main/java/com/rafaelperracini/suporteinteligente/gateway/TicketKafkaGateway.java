package com.rafaelperracini.suporteinteligente.gateway;

import com.rafaelperracini.suporteinteligente.entity.TicketEntity;

public interface TicketKafkaGateway {

    void publicarTicket(TicketEntity ticket);

    void publicarTicketAnalisado(TicketEntity ticket);
}
