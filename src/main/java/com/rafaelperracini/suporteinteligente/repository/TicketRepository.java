package com.rafaelperracini.suporteinteligente.repository;

import com.rafaelperracini.suporteinteligente.entity.TicketEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TicketRepository
        extends JpaRepository<TicketEntity, String>, JpaSpecificationExecutor<TicketEntity> {
}
