package com.l.erp.authservice.repositorios;

import com.l.erp.authservice.dominio.AsaasApiKeyEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface AsaasApiKeyEventRepository extends JpaRepository<AsaasApiKeyEvent, UUID> {

    boolean existsByEventId(String eventId);

    List<AsaasApiKeyEvent> findAllByOrderByReceivedAtDesc(Pageable pageable);
}
