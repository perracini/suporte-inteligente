package com.rafaelperracini.suporteinteligente.service.impl;

import com.rafaelperracini.suporteinteligente.service.PublicadorAposCommit;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.function.Consumer;

/**
 * Implementacao baseada em {@link TransactionSynchronizationManager}: o efeito
 * colateral so e executado se o commit acontecer.
 *
 * <p>Se nao houver transacao ativa, lanca {@link IllegalStateException}.
 * Nao existe fallback seguro: publicar sem commit garantido violaria a regra
 * "so envia se salvar no banco". Cair aqui sem transacao indica bug no chamador
 * (faltou {@code @Transactional} ou {@code TransactionTemplate}).
 * Consumer<T>	(T) -> void	recebe um T, não retorna nada -> não confundir com Consumer do Kafka
 */
@Component
public class PublicadorAposCommitImpl implements PublicadorAposCommit {

    @Override
    public <T> void executar(T evento, Consumer<T> publisher) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            throw new IllegalStateException(
                    "PublicadorAposCommit chamado fora de contexto transacional — "
                    + "publicar sem commit garantido violaria a regra "
                    + "'so envia se salvar no banco'. Envolva a chamada em "
                    + "@Transactional ou TransactionTemplate.");
        }

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                publisher.accept(evento);
            }
        });
    }
}
