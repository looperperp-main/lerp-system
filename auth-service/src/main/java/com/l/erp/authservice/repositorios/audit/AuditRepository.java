package com.l.erp.authservice.repositorios.audit;

import com.l.erp.authservice.dominio.audit.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AuditRepository extends JpaRepository<AuditLog, Long> {

    /** Todos os eventos de uma operação (rastreador por correlationId — diagnóstico). */
    List<AuditLog> findByCorrelationIdOrderByEventDateAsc(UUID correlationId);

    /** Últimos acessos do próprio usuário ("Minha Conta"). */
    List<AuditLog> findTop10ByActorUserIdAndActionInOrderByEventDateDesc(UUID actorUserId, List<String> actions);

    /**
     * Listagem com filtros. {@code targetType} e {@code targetId} nulos não filtram;
     * {@code actorName} vazio não filtra (inclui atores sem cadastro, como os de sistema);
     * {@code action} vazia casa com tudo e o período é sempre fechado (quem chama informa os limites),
     * porque o PostgreSQL não infere o tipo de parâmetro nulo em CONCAT nem em comparação de data.
     */
    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:targetType IS NULL OR a.targetType = :targetType)
              AND (:targetId IS NULL OR a.targetId = :targetId)
              AND (:actorName = '' OR a.actorUserId IN (
                    SELECT u.id FROM UserAccount u
                    WHERE UPPER(u.displayName) LIKE UPPER(CONCAT('%', :actorName, '%'))))
              AND UPPER(a.action) LIKE UPPER(CONCAT('%', :action, '%'))
              AND a.eventDate >= :de
              AND a.eventDate < :ate
            """)
    Page<AuditLog> search(@Param("targetType") String targetType,
                          @Param("targetId") UUID targetId,
                          @Param("actorName") String actorName,
                          @Param("action") String action,
                          @Param("de") Instant de,
                          @Param("ate") Instant ate,
                          Pageable pageable);
}
