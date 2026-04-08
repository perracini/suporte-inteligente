package com.rafaelperracini.suporteinteligente.dto;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Confirmacao de recebimento do ticket")
public record TicketResponse(

        @Schema(description = "ID gerado para o ticket", example = "550e8400-e29b-41d4-a716-446655440000")
        String id,

        @Schema(description = "Status atual do ticket", example = "PENDENTE")
        String status,

        @Schema(description = "Informacao sobre o processamento", example = "Ticket enviado para analise. Consulte GET /api/tickets/{id} em alguns segundos.")
        String info
) {}
