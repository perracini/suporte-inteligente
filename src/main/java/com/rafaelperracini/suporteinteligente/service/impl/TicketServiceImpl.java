package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.dto.TicketAnalisadoResponse;
import com.rafaelperracini.suporteinteligente.dto.TicketRequest;
import com.rafaelperracini.suporteinteligente.dto.TicketResponse;
import com.rafaelperracini.suporteinteligente.entity.StatusTicket;
import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import com.rafaelperracini.suporteinteligente.gateway.TicketKafkaGateway;
import com.rafaelperracini.suporteinteligente.repository.TicketRepository;
import com.rafaelperracini.suporteinteligente.service.CategorizadorService;
import com.rafaelperracini.suporteinteligente.service.ClassificadorUrgenciaService;
import com.rafaelperracini.suporteinteligente.service.GeradorRespostaService;
import com.rafaelperracini.suporteinteligente.service.TicketService;
import com.rafaelperracini.suporteinteligente.exception.TicketNaoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.function.Consumer;

@Service
public class TicketServiceImpl implements TicketService {

    private static final Logger log = LoggerFactory.getLogger(TicketServiceImpl.class);

    private final TicketRepository repository;
    private final TicketKafkaGateway kafkaGateway;
    private final ClassificadorUrgenciaService classificadorUrgencia;
    private final CategorizadorService categorizador;
    private final GeradorRespostaService geradorResposta;

    public TicketServiceImpl(TicketRepository repository,
                             TicketKafkaGateway kafkaGateway,
                             ClassificadorUrgenciaService classificadorUrgencia,
                             CategorizadorService categorizador,
                             GeradorRespostaService geradorResposta) {
        this.repository = repository;
        this.kafkaGateway = kafkaGateway;
        this.classificadorUrgencia = classificadorUrgencia;
        this.categorizador = categorizador;
        this.geradorResposta = geradorResposta;
    }

    @Override
    @Transactional
    public TicketResponse criar(TicketRequest request) {
        String id = UUID.randomUUID().toString();

        TicketEntity ticket = new TicketEntity(
                id,
                request.cliente(),
                request.email(),
                request.assunto(),
                request.descricao(),
                StatusTicket.PENDENTE,
                LocalDateTime.now()
        );

        repository.save(ticket);

        // Publica no Kafka APENAS apos o commit do banco — evita "evento fantasma"
        // caso o commit falhe depois do publish.
        publicarAposCommit(ticket, kafkaGateway::publicarTicket);

        log.info("Ticket criado, publicacao no Kafka agendada para apos commit: {}", id);

        return new TicketResponse(id, StatusTicket.PENDENTE.name(),
                "Ticket enviado para analise. Consulte GET /api/tickets/" + id + " em alguns segundos.");
    }

    @Override
    @Transactional
    public void processar(String ticketId) {
        TicketEntity ticket = repository.findById(ticketId)
                .orElseThrow(() -> new TicketNaoEncontradoException(ticketId));

        ticket.setStatus(StatusTicket.ANALISANDO);
        repository.save(ticket);
        log.info("Ticket {} — iniciando analise com IA (3 estagios)...", ticketId);

        try {
            String urgencia = classificadorUrgencia.classificar(ticket.getAssunto(), ticket.getDescricao());
            ticket.setUrgencia(urgencia);
            log.info("Ticket {} — estagio 1/3 concluido: urgencia={}", ticketId, urgencia);

            String categoria = categorizador.categorizar(ticket.getAssunto(), ticket.getDescricao());
            ticket.setCategoria(categoria);
            log.info("Ticket {} — estagio 2/3 concluido: categoria={}", ticketId, categoria);

            String sugestao = geradorResposta.gerarResposta(
                    ticket.getAssunto(), ticket.getDescricao(), urgencia, categoria);
            ticket.setSugestaoResposta(sugestao);
            log.info("Ticket {} — estagio 3/3 concluido: sugestao de resposta gerada", ticketId);

            ticket.setStatus(StatusTicket.ANALISADO);
            ticket.setAnalisadoEm(LocalDateTime.now());
        } catch (Exception e) {
            log.error("Ticket {} — erro na analise: {}", ticketId, e.getMessage());
            ticket.setStatus(StatusTicket.ERRO);
        }

        repository.save(ticket);

        // Publica no Kafka APENAS apos o commit do banco.
        // Se o commit falhar, o evento nao e enviado e o ticket permanece em estado
        // consistente (sem publicacao "fantasma" que nao reflita o banco).
        publicarAposCommit(ticket, kafkaGateway::publicarTicketAnalisado);
    }

    /**
     * Executa a publicacao no Kafka apenas apos o commit bem-sucedido da transacao atual.
     *
     * <p>Por que: quando o evento externo depende do estado persistido no banco,
     * publicar antes do commit pode gerar "eventos fantasmas" — consumidores recebem
     * um evento que nao corresponde a nenhum dado salvo (caso o commit falhe depois).
     *
     * <p>Se nao houver transacao ativa (ex.: testes unitarios ou chamadas fora de escopo
     * transacional), publica imediatamente como fallback seguro.
     */
    private void publicarAposCommit(TicketEntity ticket, Consumer<TicketEntity> publisher) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publisher.accept(ticket);
                }
            });
        } else {
            publisher.accept(ticket);
        }
    }

    @Override
    public TicketAnalisadoResponse buscarPorId(String id) {
        TicketEntity ticket = repository.findById(id)
                .orElseThrow(() -> new TicketNaoEncontradoException(id));
        return toResponse(ticket);
    }

    @Override
    public Page<TicketAnalisadoResponse> listarAnalisados(String urgencia, String categoria, Pageable pageable) {
        Page<TicketEntity> tickets;

        if (urgencia != null && categoria != null) {
            tickets = repository.findByStatusAndUrgenciaAndCategoria(
                    StatusTicket.ANALISADO, urgencia, categoria, pageable);
        } else if (urgencia != null) {
            tickets = repository.findByStatusAndUrgencia(StatusTicket.ANALISADO, urgencia, pageable);
        } else if (categoria != null) {
            tickets = repository.findByStatusAndCategoria(StatusTicket.ANALISADO, categoria, pageable);
        } else {
            tickets = repository.findByStatus(StatusTicket.ANALISADO, pageable);
        }

        return tickets.map(this::toResponse);
    }

    private TicketAnalisadoResponse toResponse(TicketEntity ticket) {
        return new TicketAnalisadoResponse(
                ticket.getId(),
                ticket.getCliente(),
                ticket.getEmail(),
                ticket.getAssunto(),
                ticket.getDescricao(),
                ticket.getStatus().name(),
                ticket.getUrgencia(),
                ticket.getCategoria(),
                ticket.getSugestaoResposta(),
                ticket.getCriadoEm(),
                ticket.getAnalisadoEm()
        );
    }
}
