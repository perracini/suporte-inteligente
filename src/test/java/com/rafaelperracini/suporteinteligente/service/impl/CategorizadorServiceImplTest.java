package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategorizadorServiceImplTest {

    @Mock
    private OllamaGateway ollamaGateway;

    @InjectMocks
    private CategorizadorServiceImpl service;

    @Test
    void deveCategorizarComoFinanceiro() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("FINANCEIRO");
        String resultado = service.categorizar("Cobranca indevida", "Fui cobrada duas vezes");
        assertEquals("FINANCEIRO", resultado);
    }

    @Test
    void deveCategorizarComoTecnico() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("TECNICO");
        String resultado = service.categorizar("Bug no sistema", "Tela trava ao clicar");
        assertEquals("TECNICO", resultado);
    }

    @Test
    void deveCategorizarComoComercial() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("COMERCIAL");
        String resultado = service.categorizar("Duvida sobre plano", "Qual o preco do plano premium?");
        assertEquals("COMERCIAL", resultado);
    }

    @Test
    void deveRetornarOutrosQuandoRespostaInvalida() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("nao sei classificar isso");
        String resultado = service.categorizar("Assunto generico", "Descricao generica");
        assertEquals("OUTROS", resultado);
    }

    @Test
    void deveExtrairCategoriaComTextoAoRedor() {
        when(ollamaGateway.chat(anyString(), anyString())).thenReturn("Eu classifico como FINANCEIRO pois envolve cobranca");
        String resultado = service.categorizar("Teste", "Teste");
        assertEquals("FINANCEIRO", resultado);
    }
}
