package com.rafaelperracini.suporteinteligente.repository;

import com.rafaelperracini.suporteinteligente.entity.StatusTicket;
import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface TicketRepository extends JpaRepository<TicketEntity, String> {

    List<TicketEntity> findByStatus(StatusTicket status);

    List<TicketEntity> findByUrgencia(String urgencia);

    List<TicketEntity> findByCategoria(String categoria);

    List<TicketEntity> findByStatusAndUrgencia(StatusTicket status, String urgencia);

    List<TicketEntity> findByStatusAndCategoria(StatusTicket status, String categoria);
}
