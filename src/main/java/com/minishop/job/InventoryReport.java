package com.minishop.job;

import com.minishop.config.ShopProperties;
import com.minishop.repository.ProductRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnProperty(name = "shop.inventory-report-enabled", havingValue = "true")
public class InventoryReport {
    private static final Logger log = LoggerFactory.getLogger(InventoryReport.class);
    private final ProductRepository products;
    private final ShopProperties properties;

    public InventoryReport(ProductRepository products, ShopProperties properties) {
        this.products = products;
        this.properties = properties;
    }

    @Scheduled(initialDelayString = "${shop.inventory-report-interval}",
            fixedDelayString = "${shop.inventory-report-interval}")
    public void report() {
        int threshold = properties.lowStockThreshold();
        log.info("Active products with stock at or below {}: {}", threshold,
                products.countByActiveTrueAndStockQuantityLessThanEqual(threshold));
    }
}
