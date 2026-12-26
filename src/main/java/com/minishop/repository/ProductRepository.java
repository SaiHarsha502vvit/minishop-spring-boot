package com.minishop.repository;

import com.minishop.entity.Product;
import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
    @EntityGraph(attributePaths = "category")
    @Query("""
            select p from Product p where (:includeInactive = true or p.active = true)
              and (:categoryId is null or p.category.id = :categoryId)
              and (lower(p.name) like :pattern escape '!' or lower(p.description) like :pattern escape '!')
            """)
    Page<Product> search(boolean includeInactive, Long categoryId, String pattern, Pageable pageable);

    @EntityGraph(attributePaths = "category")
    Optional<Product> findByIdAndActiveTrue(long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> lockById(long id);

    boolean existsByCategoryId(long categoryId);
    boolean existsByName(String name);
    long countByActiveTrueAndStockQuantityLessThanEqual(int threshold);
}
