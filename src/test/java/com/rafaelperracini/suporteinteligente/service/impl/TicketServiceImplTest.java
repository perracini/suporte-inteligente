package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.dto.TicketAnalisadoResponse;
import com.rafaelperracini.suporteinteligente.dto.TicketRequest;
import com.rafaelperracini.suporteinteligente.dto.TicketResponse;
import com.rafaelperracini.suporteinteligente.entity.StatusTicket;
import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import com.rafaelperracini.suporteinteligente.exception.TicketNaoEncontradoException;
import com.rafaelperracini.suporteinteligente.gateway.TicketKafkaGateway;
import com.rafaelperracini.suporteinteligente.repository.TicketRepository;
import com.rafaelperracini.suporteinteligente.service.CategorizadorService;
import com.rafaelperracini.suporteinteligente.service.ClassificadorUrgenciaService;
import com.rafaelperracini.suporteinteligente.service.GeradorRespostaService;
import com.rafaelperracini.suporteinteligente.service.PublicadorAposCommit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TicketServiceImplTest {

    @Mock
    private TicketRepository repository;

    @Mock
    private TicketKafkaGateway kafkaGateway;

    @Mock
    private ClassificadorUrgenciaService classificadorUrgencia;

    @Mock
    private CategorizadorService categorizador;

    @Mock
    private GeradorRespostaService geradorResposta;

    @Mock
    private PlatformTransactionManager transactionManager;

    @Mock
    private PublicadorAposCommit publicadorAposCommit;

    @InjectMocks
    private TicketServiceImpl service;

    @BeforeEach
    void stubCommonMocks() {
        // TransactionTemplate usa este transactionManager: devolver um status dummy
        // faz execute() apenas rodar o callback e "commitar" (no-op no mock).
        // lenient() porque nem todos os testes (ex.: buscarPorId) passam pelo TransactionTemplate.
        lenient().when(transactionManager.getTransaction(any())).thenReturn(new SimpleTransactionStatus());
        // save() devolve a propria entidade, igual o comportamento real do Spring Data JPA.
        lenient().when(repository.save(any(TicketEntity.class))).thenAnswer(i -> i.getArgument(0));
        // PublicadorAposCommit em teste: simula o "afterCommit" rodando o consumer
        // imediatamente, ja que nao ha transacao real para commitar. Lenient porque
        // testes que nao chamam criar/processar nao passam por aqui.
        lenient().doAnswer(invocation -> {
            Object evento = invocation.getArgument(0);
            Consumer<Object> publisher = invocation.getArgument(1);
            publisher.accept(evento);
            return null;
        }).when(publicadorAposCommit).executar(any(), any());
    }

    @Test
    void deveCriarTicketComStatusPendente() {
        TicketRequest request = new TicketRequest("Maria", "maria@email.com", "Bug", "Sistema travou");

        TicketResponse response = service.criar(request);

        assertNotNull(response.id());
        assertEquals("PENDENTE", response.status());
        verify(repository).save(any(TicketEntity.class));
        verify(kafkaGateway).publicarTicket(any(TicketEntity.class));
    }

    @Test
    void deveProcessarTicketComSucesso() {
        TicketEntity ticket = criarTicketMock();
        when(repository.findById("123")).thenReturn(Optional.of(ticket));
        when(classificadorUrgencia.classificar(anyString(), anyString())).thenReturn("ALTA");
        when(categorizador.categorizar(anyString(), anyString())).thenReturn("TECNICO");
        when(geradorResposta.gerarResposta(anyString(), anyString(), anyString(), anyString()))
                .thenReturn("Sugestao de resposta");

        service.processar("123");

        assertEquals(StatusTicket.ANALISADO, ticket.getStatus());
        assertEquals("ALTA", ticket.getUrgencia());
        assertEquals("TECNICO", ticket.getCategoria());
        assertEquals("Sugestao de resposta", ticket.getSugestaoResposta());
        assertNotNull(ticket.getAnalisadoEm());
        verify(repository, times(2)).save(ticket);
        verify(kafkaGateway).publicarTicketAnalisado(ticket);
    }

    @Test
    void deveMarcarErroQuandoIaFalha() {
        TicketEntity ticket = criarTicketMock();
        when(repository.findById("123")).thenReturn(Optional.of(ticket));
        when(classificadorUrgencia.classificar(anyString(), anyString()))
                .thenThrow(new RuntimeException("Ollama fora do ar"));

        service.processar("123");

        assertEquals(StatusTicket.ERRO, ticket.getStatus());
        verify(repository, times(2)).save(ticket);
        verify(kafkaGateway).publicarTicketAnalisado(ticket);
    }

    @Test
    void deveLancarExceptionQuandoTicketNaoEncontrado() {
        when(repository.findById("inexistente")).thenReturn(Optional.empty());

        assertThrows(TicketNaoEncontradoException.class,
                () -> service.buscarPorId("inexistente"));
    }

    @Test
    void deveBuscarTicketPorId() {
        TicketEntity ticket = criarTicketMock();
        ticket.setStatus(StatusTicket.ANALISADO);
        ticket.setUrgencia("MEDIA");
        ticket.setCategoria("COMERCIAL");
        when(repository.findById("123")).thenReturn(Optional.of(ticket));

        TicketAnalisadoResponse response = service.buscarPorId("123");

        assertEquals("123", response.id());
        assertEquals("Maria", response.cliente());
        assertEquals("ANALISADO", response.status());
        assertEquals("MEDIA", response.urgencia());
    }

    private TicketEntity criarTicketMock() {
        return new TicketEntity("123", "Maria", "maria@email.com",
                "Bug no sistema", "O sistema travou ao clicar no botao",
                StatusTicket.PENDENTE, LocalDateTime.now());
    }
}
