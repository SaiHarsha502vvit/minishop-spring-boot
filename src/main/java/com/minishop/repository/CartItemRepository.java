package com.minishop.repository;

import com.minishop.entity.CartItem;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CartItemRepository extends JpaRepository<CartItem, Long> {
    @EntityGraph(attributePaths = "product")
    List<CartItem> findByUserIdOrderById(long userId);

    Optional<CartItem> findByIdAndUserId(long id, long userId);

    Optional<CartItem> findByUserIdAndProductId(long userId, long productId);

    interface CheckoutLine {
        long getProductId();
        int getQuantity();
    }

    @Query("""
            select c.product.id as productId, c.quantity as quantity
            from CartItem c where c.user.id = :userId order by c.product.id
            """)
    List<CheckoutLine> findCheckoutLines(long userId);

    @Modifying
    @Query("delete from CartItem c where c.user.id = :userId")
    void clear(long userId);
}
