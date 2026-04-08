package com.rafaelperracini.suporteinteligente.repository;

import com.rafaelperracini.suporteinteligente.entity.StatusTicket;
import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TicketRepository extends JpaRepository<TicketEntity, String> {

    Page<TicketEntity> findByStatus(StatusTicket status, Pageable pageable);

    Page<TicketEntity> findByStatusAndUrgencia(StatusTicket status, String urgencia, Pageable pageable);

    Page<TicketEntity> findByStatusAndCategoria(StatusTicket status, String categoria, Pageable pageable);

    Page<TicketEntity> findByStatusAndUrgenciaAndCategoria(StatusTicket status, String urgencia, String categoria, Pageable pageable);
}
