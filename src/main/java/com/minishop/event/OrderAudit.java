package com.minishop.event;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
public class OrderAudit {
    private static final Logger log = LoggerFactory.getLogger(OrderAudit.class);

    @TransactionalEventListener
    public void afterCommit(OrderCreated event) {
        log.info("Order created: {}", event.orderId());
    }
}
