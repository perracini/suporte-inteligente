package com.rafaelperracini.suporteinteligente.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.LocalDateTime;

@Schema(description = "Resultado completo da analise de um ticket pela IA")
public record TicketAnalisadoResponse(

        @Schema(description = "ID do ticket")
        String id,

        @Schema(description = "Nome do cliente")
        String cliente,

        @Schema(description = "E-mail do cliente")
        String email,

        @Schema(description = "Assunto do ticket")
        String assunto,

        @Schema(description = "Descricao do problema")
        String descricao,

        @Schema(description = "Status do ticket", example = "ANALISADO")
        String status,

        @Schema(description = "Nivel de urgencia classificado pela IA", example = "ALTA")
        String urgencia,

        @Schema(description = "Categoria do ticket classificada pela IA", example = "FINANCEIRO")
        String categoria,

        @Schema(description = "Sugestao de resposta gerada pela IA")
        String sugestaoResposta,

        @Schema(description = "Data de criacao do ticket", example = "2026-04-10T14:30:00.123")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
        LocalDateTime criadoEm,

        @Schema(description = "Data em que a analise foi concluida", example = "2026-04-10T14:30:15.456")
        @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss.SSS")
        LocalDateTime analisadoEm
) {}
