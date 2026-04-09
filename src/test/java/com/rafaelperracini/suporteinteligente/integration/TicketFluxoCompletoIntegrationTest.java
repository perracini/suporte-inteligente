package com.rafaelperracini.suporteinteligente.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.time.Duration;

import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.equalTo;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Teste de integracao ponta a ponta:
 *
 * <ul>
 *   <li>Sobe o contexto Spring completo (Web + JPA + Postgres embutido + Kafka embutido + Consumer)</li>
 *   <li>Mocka apenas o {@link OllamaGateway} — nao dependemos do Ollama local no CI</li>
 *   <li>POST /api/tickets -> publica no Kafka -> consumer processa -> persiste no banco</li>
 *   <li>Polling com Awaitility ate o status ficar ANALISADO</li>
 *   <li>GET /api/tickets/{id} -> valida urgencia/categoria/sugestao vindos do mock</li>
 * </ul>
 *
 * <p>Valida o fluxo real incluindo serializacao/desserializacao JSON no Kafka,
 * camada HTTP, @KafkaListener, @Transactional e publicacao apos commit.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class TicketFluxoCompletoIntegrationTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private OllamaGateway ollamaGateway;

    private MockMvc mockMvc;

    @Test
    void deveCriarProcessarEConsultarTicketComSucesso() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

        // Stub do Ollama: cada system prompt e identificado por um trecho unico.
        // O classificador de urgencia mantem "Classifique o ticket como CRITICA".
        // O categorizador mantem "categoriza tickets por departamento".
        // O gerador de resposta mantem "assistente de suporte tecnico que gera sugestoes".
        when(ollamaGateway.chat(contains("Classifique o ticket como CRITICA"), anyString()))
                .thenReturn("ALTA");
        when(ollamaGateway.chat(contains("categoriza tickets por departamento"), anyString()))
                .thenReturn("TECNICO");
        when(ollamaGateway.chat(contains("assistente de suporte tecnico que gera sugestoes"), anyString()))
                .thenReturn("Ola, recebemos seu ticket e ja estamos analisando. Retornaremos em breve.");

        String payload = """
                {
                  "cliente": "Maria Silva",
                  "email": "maria@email.com",
                  "assunto": "Sistema fora do ar",
                  "descricao": "O sistema principal caiu e todos os usuarios estao sem acesso."
                }
                """;

        // POST /api/tickets -> HTTP 202 + id + status PENDENTE
        String response = mockMvc.perform(post("/api/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.id").exists())
                .andReturn()
                .getResponse()
                .getContentAsString();

        JsonNode json = objectMapper.readTree(response);
        String ticketId = json.get("id").asText();

        // Aguarda o consumer Kafka processar o ticket (assincrono)
        await().atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() ->
                        mockMvc.perform(get("/api/tickets/" + ticketId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("ANALISADO"))
                                .andExpect(jsonPath("$.urgencia").value("ALTA"))
                                .andExpect(jsonPath("$.categoria").value("TECNICO"))
                                .andExpect(jsonPath("$.sugestaoResposta",
                                        equalTo("Ola, recebemos seu ticket e ja estamos analisando. Retornaremos em breve."))));
    }

    @Test
    void deveMarcarTicketComoErroQuandoIAFalha() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

        // Stub: IA lanca excecao
        when(ollamaGateway.chat(anyString(), anyString()))
                .thenThrow(new RuntimeException("Ollama fora do ar"));

        String payload = """
                {
                  "cliente": "Joao Santos",
                  "email": "joao@email.com",
                  "assunto": "Duvida",
                  "descricao": "Teste de falha na IA"
                }
                """;

        String response = mockMvc.perform(post("/api/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isAccepted())
                .andReturn()
                .getResponse()
                .getContentAsString();

        String ticketId = objectMapper.readTree(response).get("id").asText();

        // Mesmo com falha na IA o ticket deve ficar em estado ERRO (nao quebrar)
        await().atMost(Duration.ofSeconds(15))
                .pollInterval(Duration.ofMillis(500))
                .untilAsserted(() ->
                        mockMvc.perform(get("/api/tickets/" + ticketId))
                                .andExpect(status().isOk())
                                .andExpect(jsonPath("$.status").value("ERRO")));
    }

    @Test
    void deveRetornar400QuandoPayloadInvalido() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

        String payloadInvalido = """
                {
                  "cliente": "",
                  "email": "email-invalido",
                  "assunto": "x",
                  "descricao": ""
                }
                """;

        mockMvc.perform(post("/api/tickets")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payloadInvalido))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deveRetornar404QuandoTicketInexistente() throws Exception {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).build();

        mockMvc.perform(get("/api/tickets/id-inexistente"))
                .andExpect(status().isNotFound());
    }
}
