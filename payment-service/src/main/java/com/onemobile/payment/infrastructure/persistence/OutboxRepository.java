package com.onemobile.payment.infrastructure.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OutboxRepository extends JpaRepository<OutboxEntity, UUID> {

    /**
     * Fetch a batch of unpublished rows for the relay. {@code FOR UPDATE SKIP LOCKED} lets
     * multiple relay instances (or app replicas) poll concurrently without processing the same
     * row twice — each grabs a different, unlocked slice.
     */
    @Query(value = """
            SELECT * FROM outbox
            WHERE status = 'NEW'
            ORDER BY created_at
            LIMIT :batchSize
            FOR UPDATE SKIP LOCKED
            """, nativeQuery = true)
    List<OutboxEntity> lockNextBatch(@Param("batchSize") int batchSize);
}
