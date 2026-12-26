package com.minishop.repository;

import com.minishop.entity.ShopOrder;
import com.minishop.entity.ShopOrder.Status;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShopOrderRepository extends JpaRepository<ShopOrder, Long> {
    Optional<ShopOrder> findByUserIdAndCheckoutKey(long userId, UUID checkoutKey);
    Optional<ShopOrder> findByIdAndUserId(long id, long userId);
    Page<ShopOrder> findByUserId(long userId, Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<ShopOrder> findAll(Pageable pageable);

    @EntityGraph(attributePaths = "user")
    Page<ShopOrder> findByStatus(Status status, Pageable pageable);

    interface StatusTotal {
        Status getStatus();
        long getCount();
    }

    @Query("select o.status as status, count(o) as count from ShopOrder o group by o.status")
    List<StatusTotal> countByStatus();

    @EntityGraph(attributePaths = {"items", "user"})
    @Query("select distinct o from ShopOrder o where o.id in :ids")
    List<ShopOrder> fetchPageDetails(List<Long> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id")
    Optional<ShopOrder> lockById(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from ShopOrder o where o.id = :id and o.user.id = :userId")
    Optional<ShopOrder> lockOwned(long id, long userId);
}
