package com.rafaelperracini.suporteinteligente.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Schema(description = "Dados para abertura de um ticket de suporte")
public record TicketRequest(

        @Schema(description = "Nome do cliente", example = "Maria Silva")
        @NotBlank(message = "Cliente e obrigatorio")
        String cliente,

        @Schema(description = "E-mail do cliente", example = "maria@email.com")
        @NotBlank(message = "E-mail e obrigatorio")
        @Email(message = "E-mail invalido")
        String email,

        @Schema(description = "Assunto do ticket", example = "Erro ao processar pagamento")
        @NotBlank(message = "Assunto e obrigatorio")
        String assunto,

        @Schema(description = "Descricao detalhada do problema", example = "Ao tentar finalizar a compra com cartao de credito, o sistema retorna erro 500 e nao conclui o pagamento.")
        @NotBlank(message = "Descricao e obrigatoria")
        String descricao
) {}
