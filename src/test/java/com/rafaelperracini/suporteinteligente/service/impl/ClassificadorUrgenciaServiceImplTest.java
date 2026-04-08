package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ClassificadorUrgenciaServiceImplTest {

    @Mock
    private OllamaGateway ollamaGateway;

    @InjectMocks
    private ClassificadorUrgenciaServiceImpl service;

    @Test
    void deveClassificarComoCritica() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("CRITICA");
        String resultado = service.classificar("Sistema fora do ar", "Nenhum usuario consegue acessar");
        assertEquals("CRITICA", resultado);
    }

    @Test
    void deveClassificarComoAlta() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("ALTA");
        String resultado = service.classificar("Erro no pagamento", "Cartao nao processa");
        assertEquals("ALTA", resultado);
    }

    @Test
    void deveClassificarComoMedia() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("MEDIA");
        String resultado = service.classificar("Relatorio com layout errado", "Colunas desalinhadas");
        assertEquals("MEDIA", resultado);
    }

    @Test
    void deveClassificarComoBaixa() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("BAIXA");
        String resultado = service.classificar("Sugestao de melhoria", "Poderiam adicionar modo escuro");
        assertEquals("BAIXA", resultado);
    }

    @Test
    void deveRetornarMediaQuandoRespostaInvalida() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("resposta inesperada da IA");
        String resultado = service.classificar("Qualquer coisa", "Descricao");
        assertEquals("MEDIA", resultado);
    }

    @Test
    void deveExtrairUrgenciaComTextoAoRedor() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("A urgencia e ALTA por causa do impacto");
        String resultado = service.classificar("Teste", "Teste");
        assertEquals("ALTA", resultado);
    }
}
