package com.minishop.event;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.minishop.entity.Product;
import org.springframework.context.ApplicationEventPublisher;

public record ProductRestocked(long productId, Instant occurredAt) {
    public static void publishIfAvailable(ApplicationEventPublisher events, Product product, boolean wasAvailable) {
        if (!wasAvailable && product.isAvailable()) {
            events.publishEvent(new ProductRestocked(product.getId(), Instant.now().truncatedTo(ChronoUnit.MICROS)));
        }
    }
}
