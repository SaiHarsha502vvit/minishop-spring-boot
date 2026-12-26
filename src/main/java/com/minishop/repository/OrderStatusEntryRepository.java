package com.minishop.repository;

import java.util.Collection;
import java.util.List;

import com.minishop.entity.OrderStatusEntry;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderStatusEntryRepository extends JpaRepository<OrderStatusEntry, Long> {
    List<OrderStatusEntry> findByOrderIdInOrderById(Collection<Long> ids);
}
