package com.minishop.repository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import com.minishop.entity.RestockWatch;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface RestockWatchRepository extends JpaRepository<RestockWatch, Long> {
    Optional<RestockWatch> findByUserIdAndProductId(long userId, long productId);

    @EntityGraph(attributePaths = "product")
    List<RestockWatch> findByUserIdOrderByUnreadDescWatchedAtDescIdDesc(long userId);

    @Modifying(flushAutomatically = true)
    @Query("update RestockWatch w set w.notifiedAt = :occurredAt, w.unread = true where w.product.id = :productId")
    void notifyWatchers(long productId, Instant occurredAt);
}
