package com.rafaelperracini.suporteinteligente.service;

import com.rafaelperracini.suporteinteligente.dto.TicketAnalisadoResponse;
import com.rafaelperracini.suporteinteligente.dto.TicketRequest;
import com.rafaelperracini.suporteinteligente.dto.TicketResponse;

import java.util.List;

public interface TicketService {

    TicketResponse criar(TicketRequest request);

    void processar(String ticketId);

    TicketAnalisadoResponse buscarPorId(String id);

    List<TicketAnalisadoResponse> listarAnalisados(String urgencia, String categoria);
}
