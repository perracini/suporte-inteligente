package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import com.rafaelperracini.suporteinteligente.service.GeradorRespostaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class GeradorRespostaServiceImpl implements GeradorRespostaService {

    private static final Logger log = LoggerFactory.getLogger(GeradorRespostaServiceImpl.class);

    private static final String SYSTEM_PROMPT =
            "Voce e um assistente de suporte tecnico que gera sugestoes de resposta para atendentes. " +
            "Com base no ticket, na urgencia e na categoria, gere uma resposta profissional e empatica " +
            "que o atendente pode usar como base para responder ao cliente.\n\n" +
            "Requisitos da resposta:\n" +
            "- Cumprimentar o cliente pelo nome\n" +
            "- Demonstrar que o problema foi compreendido\n" +
            "- Informar os proximos passos\n" +
            "- Se urgencia CRITICA ou ALTA, indicar prioridade no atendimento\n" +
            "- Manter tom profissional e cordial\n" +
            "- Maximo 4 paragrafos";

    private final OllamaGateway ollamaGateway;

    public GeradorRespostaServiceImpl(OllamaGateway ollamaGateway) {
        this.ollamaGateway = ollamaGateway;
    }

    @Override
    public String gerarResposta(String assunto, String descricao, String urgencia, String categoria) {
        String prompt = String.format(
                "Gere uma sugestao de resposta para este ticket de suporte:\n" +
                "- Assunto: %s\n" +
                "- Descricao: %s\n" +
                "- Urgencia: %s\n" +
                "- Categoria: %s",
                assunto, descricao, urgencia, categoria);

        String resposta = ollamaGateway.chat(SYSTEM_PROMPT, prompt);
        log.info("Sugestao de resposta gerada com sucesso");
        return resposta;
    }
}
