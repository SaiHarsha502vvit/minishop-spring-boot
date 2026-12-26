package com.minishop.aspect;

import java.util.concurrent.TimeUnit;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class ServiceTiming {
    private static final Logger log = LoggerFactory.getLogger(ServiceTiming.class);

    @Around("execution(* com.minishop.service.CatalogService.search(..)) || "
            + "execution(* com.minishop.service.OrderService.checkout(..))")
    public Object time(ProceedingJoinPoint call) throws Throwable {
        long start = System.nanoTime();
        try {
            return call.proceed();
        } finally {
            log.debug("{} completed in {} ms", call.getSignature().toShortString(),
                    TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        }
    }
}
