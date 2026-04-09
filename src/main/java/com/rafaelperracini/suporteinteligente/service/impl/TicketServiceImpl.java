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
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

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
    private final TransactionTemplate transactionTemplate;

    public TicketServiceImpl(TicketRepository repository,
                             TicketKafkaGateway kafkaGateway,
                             ClassificadorUrgenciaService classificadorUrgencia,
                             CategorizadorService categorizador,
                             GeradorRespostaService geradorResposta,
                             PlatformTransactionManager transactionManager) {
        this.repository = repository;
        this.kafkaGateway = kafkaGateway;
        this.classificadorUrgencia = classificadorUrgencia;
        this.categorizador = categorizador;
        this.geradorResposta = geradorResposta;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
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

    /**
     * Processa um ticket em TRES contextos distintos, intencionalmente separados:
     *
     * <ol>
     *   <li><b>TX curta</b> — marca o ticket como ANALISANDO e commita.
     *       Isso libera a connection do pool e torna o status visivel para outros leitores.</li>
     *   <li><b>Fora de transacao</b> — executa as 3 chamadas a IA (I/O externo de ate ~30s).
     *       NADA de banco aqui: manter a transacao aberta durante I/O externo segura connections e
     *       mata o pool sob carga.</li>
     *   <li><b>TX curta</b> — persiste o resultado e agenda a publicacao no Kafka via afterCommit.</li>
     * </ol>
     *
     * <p>Por que nao usar um unico {@code @Transactional} no metodo inteiro:
     * <ul>
     *   <li>Transacao longa (30s+) segura connection do pool — 10 tickets paralelos esgotam o HikariCP default.</li>
     *   <li>O status ANALISANDO nunca seria visivel: dentro de uma unica transacao, os dois
     *       {@code save()} sao vistos pelo banco apenas no commit final (so o ultimo estado).</li>
     *   <li>Retry de 3x por estagio com backoff pode chegar a 40s com a transacao aberta.</li>
     * </ul>
     *
     * <p>Por que nao chamar metodos {@code @Transactional} separados na mesma classe:
     * {@code @Transactional} funciona via proxy AOP do Spring — chamadas internas (self-invocation)
     * nao passam pelo proxy e a anotacao e ignorada. {@link TransactionTemplate} e programatica
     * e evita esse problema sem precisar extrair logica para outro bean.
     */
    @Override
    public void processar(String ticketId) {
        // Contexto 1: TX curta para marcar como ANALISANDO e liberar o pool
        TicketEntity ticket = transactionTemplate.execute(status -> {
            TicketEntity t = repository.findById(ticketId)
                    .orElseThrow(() -> new TicketNaoEncontradoException(ticketId));
            t.setStatus(StatusTicket.ANALISANDO);
            return repository.save(t);
        });

        log.info("Ticket {} — iniciando analise com IA (3 estagios) fora de transacao...", ticketId);

        // Contexto 2: SEM transacao — I/O externo (chamadas a IA)
        String urgencia = null;
        String categoria = null;
        String sugestao = null;
        boolean erro = false;

        try {
            urgencia = classificadorUrgencia.classificar(ticket.getAssunto(), ticket.getDescricao());
            log.info("Ticket {} — estagio 1/3 concluido: urgencia={}", ticketId, urgencia);

            categoria = categorizador.categorizar(ticket.getAssunto(), ticket.getDescricao());
            log.info("Ticket {} — estagio 2/3 concluido: categoria={}", ticketId, categoria);

            sugestao = geradorResposta.gerarResposta(
                    ticket.getAssunto(), ticket.getDescricao(), urgencia, categoria);
            log.info("Ticket {} — estagio 3/3 concluido: sugestao de resposta gerada", ticketId);
        } catch (Exception e) {
            log.error("Ticket {} — erro na analise: {}", ticketId, e.getMessage());
            erro = true;
        }

        // Contexto 3: TX curta para persistir o resultado e agendar publish apos commit
        final String urgenciaFinal = urgencia;
        final String categoriaFinal = categoria;
        final String sugestaoFinal = sugestao;
        final boolean erroFinal = erro;

        transactionTemplate.executeWithoutResult(status -> {
            TicketEntity t = repository.findById(ticketId)
                    .orElseThrow(() -> new TicketNaoEncontradoException(ticketId));

            if (erroFinal) {
                t.setStatus(StatusTicket.ERRO);
            } else {
                t.setUrgencia(urgenciaFinal);
                t.setCategoria(categoriaFinal);
                t.setSugestaoResposta(sugestaoFinal);
                t.setStatus(StatusTicket.ANALISADO);
                t.setAnalisadoEm(LocalDateTime.now());
            }

            TicketEntity salvo = repository.save(t);
            publicarAposCommit(salvo, kafkaGateway::publicarTicketAnalisado);
        });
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
    @Transactional(readOnly = true)
    public TicketAnalisadoResponse buscarPorId(String id) {
        TicketEntity ticket = repository.findById(id)
                .orElseThrow(() -> new TicketNaoEncontradoException(id));
        return toResponse(ticket);
    }

    @Override
    @Transactional(readOnly = true)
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
