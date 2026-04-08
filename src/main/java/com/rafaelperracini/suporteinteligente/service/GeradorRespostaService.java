package com.rafaelperracini.suporteinteligente.service;

public interface GeradorRespostaService {

    String gerarResposta(String assunto, String descricao, String urgencia, String categoria);
}
