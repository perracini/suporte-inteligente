package com.rafaelperracini.suporteinteligente.service;

import com.rafaelperracini.suporteinteligente.dto.TicketAnalisadoResponse;
import com.rafaelperracini.suporteinteligente.dto.TicketRequest;
import com.rafaelperracini.suporteinteligente.dto.TicketResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface TicketService {

    TicketResponse criar(TicketRequest request);

    void processar(String ticketId);

    TicketAnalisadoResponse buscarPorId(String id);

    Page<TicketAnalisadoResponse> listarAnalisados(String urgencia, String categoria, Pageable pageable);
}
