package com.rafaelperracini.suporteinteligente.exception;

public class TicketNaoEncontradoException extends RuntimeException {

    public TicketNaoEncontradoException(String id) {
        super("Ticket nao encontrado: " + id);
    }
}
