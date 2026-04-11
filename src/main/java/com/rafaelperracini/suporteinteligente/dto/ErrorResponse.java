package com.rafaelperracini.suporteinteligente.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Resposta padronizada de erro")
public record ErrorResponse(

        @Schema(description = "Momento do erro", example = "2026-04-10T14:30:00.123")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
        LocalDateTime timestamp,

        @Schema(description = "Codigo HTTP", example = "404")
        int status,

        @Schema(description = "Mensagem de erro", example = "Ticket nao encontrado: abc-123")
        String mensagem,

        @Schema(description = "Path da requisicao", example = "/api/tickets/abc-123")
        String path
) {}
