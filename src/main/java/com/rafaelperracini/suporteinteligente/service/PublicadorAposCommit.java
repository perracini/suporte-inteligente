package com.rafaelperracini.suporteinteligente.service;

import java.util.function.Consumer;

/**
 * Garante que um efeito colateral (ex.: publicacao em Kafka) so acontece
 * apos o commit bem-sucedido da transacao corrente.
 *
 * <p>O contrato e estrito: a chamada precisa ocorrer dentro de um contexto
 * transacional ativo. Caso contrario, a implementacao deve falhar — nao existe
 * fallback seguro, porque publicar sem commit garantido viola a regra
 * "so envia se salvar no banco".
 */
public interface PublicadorAposCommit {

    /**
     * Registra {@code publisher.accept(evento)} para ser executado apenas
     * apos o commit da transacao corrente.
     *
     * @param evento    objeto a ser entregue ao publisher apos o commit
     * @param publisher acao de publicacao (ex.: chamada ao gateway Kafka)
     * @param <T>       tipo do evento
     * @throws IllegalStateException se chamado fora de contexto transacional
     */
    <T> void executar(T evento, Consumer<T> publisher);
}
