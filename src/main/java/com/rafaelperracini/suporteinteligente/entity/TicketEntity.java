package com.rafaelperracini.suporteinteligente.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

@Entity
@Table(name = "tickets")
public class TicketEntity {

    @Id
    private String id;

    @Column(nullable = false)
    private String cliente;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false)
    private String assunto;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private StatusTicket status;

    private String urgencia;

    private String categoria;

    @Column(columnDefinition = "TEXT")
    private String sugestaoResposta;

    @Column(nullable = false)
    private LocalDateTime criadoEm;

    private LocalDateTime analisadoEm;

    public TicketEntity() {
    }

    public TicketEntity(String id, String cliente, String email, String assunto,
                        String descricao, StatusTicket status, LocalDateTime criadoEm) {
        this.id = id;
        this.cliente = cliente;
        this.email = email;
        this.assunto = assunto;
        this.descricao = descricao;
        this.status = status;
        this.criadoEm = criadoEm;
    }

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }

    public String getCliente() { return cliente; }
    public void setCliente(String cliente) { this.cliente = cliente; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getAssunto() { return assunto; }
    public void setAssunto(String assunto) { this.assunto = assunto; }

    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }

    public StatusTicket getStatus() { return status; }
    public void setStatus(StatusTicket status) { this.status = status; }

    public String getUrgencia() { return urgencia; }
    public void setUrgencia(String urgencia) { this.urgencia = urgencia; }

    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }

    public String getSugestaoResposta() { return sugestaoResposta; }
    public void setSugestaoResposta(String sugestaoResposta) { this.sugestaoResposta = sugestaoResposta; }

    public LocalDateTime getCriadoEm() { return criadoEm; }
    public void setCriadoEm(LocalDateTime criadoEm) { this.criadoEm = criadoEm; }

    public LocalDateTime getAnalisadoEm() { return analisadoEm; }
    public void setAnalisadoEm(LocalDateTime analisadoEm) { this.analisadoEm = analisadoEm; }
}
