package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import com.rafaelperracini.suporteinteligente.service.CategorizadorService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
public class CategorizadorServiceImpl implements CategorizadorService {

    private static final Logger log = LoggerFactory.getLogger(CategorizadorServiceImpl.class);

    private static final String SYSTEM_PROMPT =
            "Voce e um analista de suporte que categoriza tickets por departamento. " +
            "Categorize o ticket em uma destas categorias: FINANCEIRO, TECNICO, COMERCIAL ou OUTROS.\n\n" +
            "Criterios:\n" +
            "- FINANCEIRO: pagamento, cobranca, reembolso, nota fiscal, fatura\n" +
            "- TECNICO: bug, erro, sistema fora do ar, lentidao, integracao\n" +
            "- COMERCIAL: duvida sobre produto, preco, plano, upgrade, cancelamento\n" +
            "- OUTROS: nao se encaixa nas categorias acima\n\n" +
            "Responda APENAS com uma das quatro opcoes: FINANCEIRO, TECNICO, COMERCIAL ou OUTROS.\n" +
            "Nao adicione explicacao.";

    private final OllamaGateway ollamaGateway;

    public CategorizadorServiceImpl(OllamaGateway ollamaGateway) {
        this.ollamaGateway = ollamaGateway;
    }

    @Override
    @Cacheable(value = "categorizacoes", key = "#assunto.toLowerCase()")
    public String categorizar(String assunto, String descricao) {
        log.info("Cache MISS — chamando IA para categorizar ticket: {}", assunto);
        String prompt = String.format(
                "Categorize este ticket de suporte:\n- Assunto: %s\n- Descricao: %s",
                assunto, descricao);

        String resposta = ollamaGateway.chat(SYSTEM_PROMPT, prompt);
        String categoria = extrairCategoria(resposta);
        log.info("Categoria classificada: {}", categoria);
        return categoria;
    }

    private String extrairCategoria(String resposta) {
        String upper = resposta.toUpperCase().trim();
        if (upper.contains("FINANCEIRO")) return "FINANCEIRO";
        if (upper.contains("TECNICO") || upper.contains("TÉCNICO")) return "TECNICO";
        if (upper.contains("COMERCIAL")) return "COMERCIAL";
        return "OUTROS";
    }
}
