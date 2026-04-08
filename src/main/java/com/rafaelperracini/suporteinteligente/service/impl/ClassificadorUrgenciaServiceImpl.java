package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.gateway.OllamaGateway;
import com.rafaelperracini.suporteinteligente.service.ClassificadorUrgenciaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class ClassificadorUrgenciaServiceImpl implements ClassificadorUrgenciaService {

    private static final Logger log = LoggerFactory.getLogger(ClassificadorUrgenciaServiceImpl.class);

    private static final String SYSTEM_PROMPT =
            "Voce e um analista de suporte tecnico especializado em classificar a urgencia de tickets. " +
            "Classifique o ticket como CRITICA, ALTA, MEDIA ou BAIXA urgencia.\n\n" +
            "Criterios:\n" +
            "- CRITICA: sistema fora do ar, perda de dados, seguranca comprometida\n" +
            "- ALTA: funcionalidade principal bloqueada, impacto financeiro direto\n" +
            "- MEDIA: funcionalidade secundaria com problema, workaround disponivel\n" +
            "- BAIXA: duvida, sugestao, melhoria, problema cosmetico\n\n" +
            "Responda APENAS com uma das quatro opcoes: CRITICA, ALTA, MEDIA ou BAIXA.\n" +
            "Nao adicione explicacao.";

    private final OllamaGateway ollamaGateway;

    public ClassificadorUrgenciaServiceImpl(OllamaGateway ollamaGateway) {
        this.ollamaGateway = ollamaGateway;
    }

    @Override
    public String classificar(String assunto, String descricao) {
        String prompt = String.format(
                "Classifique a urgencia deste ticket de suporte:\n- Assunto: %s\n- Descricao: %s",
                assunto, descricao);

        String resposta = ollamaGateway.chat(SYSTEM_PROMPT, prompt);
        String urgencia = extrairUrgencia(resposta);
        log.info("Urgencia classificada: {}", urgencia);
        return urgencia;
    }

    private String extrairUrgencia(String resposta) {
        String upper = resposta.toUpperCase().trim();
        if (upper.contains("CRITICA") || upper.contains("CRÍTICA")) return "CRITICA";
        if (upper.contains("ALTA")) return "ALTA";
        if (upper.contains("MEDIA") || upper.contains("MÉDIA")) return "MEDIA";
        if (upper.contains("BAIXA")) return "BAIXA";
        return "MEDIA";
    }
}
