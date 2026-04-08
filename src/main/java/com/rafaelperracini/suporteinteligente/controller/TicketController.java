package com.rafaelperracini.suporteinteligente.controller;

import com.rafaelperracini.suporteinteligente.dto.TicketAnalisadoResponse;
import com.rafaelperracini.suporteinteligente.dto.TicketRequest;
import com.rafaelperracini.suporteinteligente.dto.TicketResponse;
import com.rafaelperracini.suporteinteligente.service.TicketService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Tickets", description = "Gestao de tickets de suporte com analise por IA")
@RestController
@RequestMapping("/api/tickets")
public class TicketController {

    private final TicketService ticketService;

    public TicketController(TicketService ticketService) {
        this.ticketService = ticketService;
    }

    @Operation(summary = "Criar ticket",
               description = "Recebe um ticket de suporte e envia para analise assincrona via Kafka. " +
                       "A IA classifica urgencia, categoriza e sugere uma resposta.")
    @ApiResponse(responseCode = "202", description = "Ticket aceito para processamento")
    @PostMapping
    public ResponseEntity<TicketResponse> criar(@Valid @RequestBody TicketRequest request) {
        TicketResponse response = ticketService.criar(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(response);
    }

    @Operation(summary = "Buscar ticket por ID",
               description = "Retorna o ticket com os dados de analise (se ja concluida)")
    @ApiResponse(responseCode = "200", description = "Ticket encontrado")
    @ApiResponse(responseCode = "404", description = "Ticket nao encontrado")
    @GetMapping("/{id}")
    public TicketAnalisadoResponse buscarPorId(
            @Parameter(description = "ID do ticket") @PathVariable String id) {
        return ticketService.buscarPorId(id);
    }

    @Operation(summary = "Listar tickets analisados",
               description = "Retorna tickets analisados pela IA com paginacao. " +
                       "Permite filtrar por urgencia e/ou categoria. " +
                       "Parametros de paginacao: page (default 0), size (default 20), sort (ex: criadoEm,desc).")
    @ApiResponse(responseCode = "200", description = "Pagina de tickets analisados")
    @GetMapping("/analisados")
    public Page<TicketAnalisadoResponse> listarAnalisados(
            @Parameter(description = "Filtro por urgencia (CRITICA, ALTA, MEDIA, BAIXA)")
            @RequestParam(required = false) String urgencia,
            @Parameter(description = "Filtro por categoria (FINANCEIRO, TECNICO, COMERCIAL, OUTROS)")
            @RequestParam(required = false) String categoria,
            @PageableDefault(size = 20, sort = "criadoEm") Pageable pageable) {
        return ticketService.listarAnalisados(urgencia, categoria, pageable);
    }
}
