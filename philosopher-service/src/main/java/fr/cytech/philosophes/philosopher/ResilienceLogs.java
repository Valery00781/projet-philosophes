package fr.cytech.philosophes.philosopher;

import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import io.github.resilience4j.retry.RetryRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
public class ResilienceLogs {

    private static final Logger log = LoggerFactory.getLogger(ResilienceLogs.class);
    private final CircuitBreakerRegistry cbRegistry;
    private final RetryRegistry retryRegistry;

    public ResilienceLogs(CircuitBreakerRegistry cbRegistry, RetryRegistry retryRegistry) {
        this.cbRegistry = cbRegistry;
        this.retryRegistry = retryRegistry;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void brancher() {
        cbRegistry.circuitBreaker("supervisor").getEventPublisher().onStateTransition(e ->
                log.warn("[CIRCUIT BREAKER] {}", e.getStateTransition()));
        retryRegistry.retry("supervisor").getEventPublisher().onRetry(e ->
                log.info("[RETRY] tentative {} échouée ({}), nouvel essai dans {}",
                        e.getNumberOfRetryAttempts(),
                        e.getLastThrowable().getClass().getSimpleName(), e.getWaitInterval()));
    }
}