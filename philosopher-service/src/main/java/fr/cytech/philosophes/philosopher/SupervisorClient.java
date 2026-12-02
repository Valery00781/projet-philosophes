package fr.cytech.philosophes.philosopher;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import io.github.resilience4j.timelimiter.annotation.TimeLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.concurrent.CompletableFuture;

@Component
public class SupervisorClient {

    private static final Logger log = LoggerFactory.getLogger(SupervisorClient.class);
    private final RestClient rest;

    public SupervisorClient(RestClient.Builder builder,
                            @Value("${philosopher.supervisor-url}") String supervisorUrl) {
        this.rest = builder.baseUrl(supervisorUrl).build();
    }

    // ===================== Section 2 (non protégé, gardé pour comparaison) =====================

    public boolean isAvailable(int fork) {
        Boolean ok = rest.get().uri("/forks/{f}/available", fork).retrieve().body(Boolean.class);
        return Boolean.TRUE.equals(ok);
    }

    public boolean take(int fork, int philosopher) {
        Boolean ok = rest.post().uri("/forks/{f}/take?philosopher={p}", fork, philosopher)
                .retrieve().body(Boolean.class);
        return Boolean.TRUE.equals(ok);
    }

    public void release(int fork, int philosopher) {
        rest.post().uri("/forks/{f}/release?philosopher={p}", fork, philosopher)
                .retrieve().toBodilessEntity();
    }

    // ===================== Sections 3.1 / 3.2 : PROTÉGÉ par Resilience4j =====================

    /**
     * Ordre imposé par Resilience4j (extérieur -> intérieur) :
     *   Retry( CircuitBreaker( TimeLimiter( appel HTTP ) ) )
     * - TimeLimiter : n'agit que sur un CompletableFuture -> l'appel tourne dans un autre thread
     * - Le fallback est sur @Retry (l'annotation la plus extérieure), sinon le Retry ne verrait jamais l'erreur
     */
    @Retry(name = "supervisor", fallbackMethod = "takePairFallback")
    @CircuitBreaker(name = "supervisor")
    @TimeLimiter(name = "supervisor")
    public CompletableFuture<PairResult> takePair(int philosopher) {
        return CompletableFuture.supplyAsync(() -> {
            Boolean ok = rest.post().uri("/forks/pair/take?philosopher={p}", philosopher)
                    .retrieve().body(Boolean.class);
            return Boolean.TRUE.equals(ok) ? PairResult.GRANTED : PairResult.REFUSED;
        });
    }

    // Fallback : mêmes paramètres + Throwable, même type de retour
    public CompletableFuture<PairResult> takePairFallback(int philosopher, Throwable e) {
        log.warn("[P{}] superviseur indisponible ({}) -> mode dégradé", philosopher, e.getClass().getSimpleName());
        return CompletableFuture.completedFuture(PairResult.UNAVAILABLE);
    }

    // Rendre les fourchettes est important : on retente 3 fois
    @Retry(name = "supervisorRelease", fallbackMethod = "releasePairFallback")
    public void releasePair(int philosopher) {
        rest.post().uri("/forks/pair/release?philosopher={p}", philosopher)
                .retrieve().toBodilessEntity();
    }

    public void releasePairFallback(int philosopher, Throwable e) {
        log.error("[P{}] impossible de rendre les fourchettes après plusieurs essais ({})",
                philosopher, e.getClass().getSimpleName());
    }
}