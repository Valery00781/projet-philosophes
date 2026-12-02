package fr.cytech.philosophes.philosopher;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import java.util.concurrent.ExecutionException;

import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentSkipListSet;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class Philosopher {

    private static final Logger log = LoggerFactory.getLogger(Philosopher.class);

    public enum State { THINKING, HUNGRY, EATING }

    private final int id, n;
    private final String mode;   // free (section 1) | supervisor (section 2) | pair (sections 3.1 / 3.2)
    private final int thinkMin, thinkMax, eatMin, eatMax;
    private final long retryMs, pauseBetweenForksMs;
    private final LamportClock clock;
    private final EventPublisher publisher;
    private final SupervisorClient supervisor;
    private final long unavailableBackoffMs;

    private volatile State state = State.THINKING;
    private volatile boolean running = true;
    private final AtomicInteger meals = new AtomicInteger();
    private final Set<Integer> heldForks = new ConcurrentSkipListSet<>();

    public Philosopher(@Value("${philosopher.id}") int id,
                       @Value("${philosopher.count}") int n,
                       @Value("${philosopher.mode}") String mode,
                       @Value("${philosopher.think-min-ms}") int thinkMin,
                       @Value("${philosopher.think-max-ms}") int thinkMax,
                       @Value("${philosopher.eat-min-ms}") int eatMin,
                       @Value("${philosopher.eat-max-ms}") int eatMax,
                       @Value("${philosopher.retry-ms}") long retryMs,
                       @Value("${philosopher.pause-between-forks-ms}") long pauseBetweenForksMs,
                       @Value("${philosopher.unavailable-backoff-ms}") long unavailableBackoffMs,
                       LamportClock clock,
                       EventPublisher publisher,
                       SupervisorClient supervisor) {
        this.id = id;
        this.n = n;
        this.mode = mode.toLowerCase();
        this.thinkMin = thinkMin;
        this.thinkMax = thinkMax;
        this.eatMin = eatMin;
        this.eatMax = eatMax;
        this.retryMs = retryMs;
        this.pauseBetweenForksMs = pauseBetweenForksMs;
        this.unavailableBackoffMs = unavailableBackoffMs;
        this.clock = clock;
        this.publisher = publisher;
        this.supervisor = supervisor;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        log.info("[P{}] démarre en mode '{}' (fourchettes F{} et F{})", id, mode, leftFork(), rightFork());
        new Thread(this::live, "philosopher-" + id).start();
    }

    private void live() {
        try {
            while (running) {
                state = State.THINKING;
                sleepRandom(thinkMin, thinkMax);

                state = State.HUNGRY;
                emit(EventType.HUNGRY);
                acquireForks();

                state = State.EATING;
                emit(EventType.EATING);
                sleepRandom(eatMin, eatMax);

                meals.incrementAndGet();
                emit(EventType.DONE);
                releaseForks();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ===================== Obtenir les fourchettes selon le mode =====================

    private void acquireForks() throws InterruptedException {
        switch (mode) {
            case "supervisor" -> {                     // section 2 : une par une
                acquireOne(leftFork());
                Thread.sleep(pauseBetweenForksMs);
                acquireOne(rightFork());
            }
            case "pair" -> acquirePair();              // sections 3.1 / 3.2 : les deux d'un coup
            default -> { }                             // free : aucune fourchette
        }
    }

    private void releaseForks() {
        try {
            switch (mode) {
                case "supervisor" -> {
                    supervisor.release(rightFork(), id);
                    supervisor.release(leftFork(), id);
                }
                case "pair" -> supervisor.releasePair(id);
                default -> { }
            }
        } catch (RuntimeException e) {
            log.warn("[P{}] impossible de rendre les fourchettes : {}", id, e.getMessage());
        }
        heldForks.clear();
    }

    // Section 2 : "elle est libre ?" puis "je la prends"
    private void acquireOne(int fork) throws InterruptedException {
        while (running) {
            try {
                if (supervisor.isAvailable(fork) && supervisor.take(fork, id)) {
                    heldForks.add(fork);
                    log.info("[P{}] a obtenu F{} (tient {})", id, fork, heldForks);
                    return;
                }
            } catch (RuntimeException e) {
                log.warn("[P{}] superviseur injoignable : {}", id, e.getMessage());
            }
            Thread.sleep(retryMs);
        }
    }

       // Sections 3.1 / 3.2 + résilience : tout ou rien, protégé par Resilience4j
    private void acquirePair() throws InterruptedException {
        while (running) {
            PairResult result;
            try {
                result = supervisor.takePair(id).get();      // attend le résultat (au plus ~2 s par tentative)
            } catch (ExecutionException | RuntimeException e) {
                result = PairResult.UNAVAILABLE;
            }

            switch (result) {
                case GRANTED -> {
                    heldForks.add(leftFork());
                    heldForks.add(rightFork());
                    log.info("[P{}] a obtenu F{} et F{}", id, leftFork(), rightFork());
                    return;
                }
                case REFUSED -> Thread.sleep(retryMs);       // fourchettes occupées : on redemande vite
                case UNAVAILABLE -> {
                    // Plan B : le superviseur a peut-être accordé la paire sans qu'on reçoive la réponse
                    // (réponse trop lente). On rend "au cas où" pour ne pas bloquer les voisins,
                    // puis on attend plus longtemps avant de réessayer.
                    supervisor.releasePair(id);
                    log.warn("[P{}] mode dégradé : nouvel essai dans {} ms", id, unavailableBackoffMs);
                    Thread.sleep(unavailableBackoffMs);
                }
            }
        }
    }

    // ===================== Utilitaires =====================

    private int leftFork() {
        return id;
    }

    private int rightFork() {
        return (id + 1) % n;
    }

    private void emit(EventType type) {
        publisher.publish(new PhilosopherEvent(id, type, clock.tick(), System.currentTimeMillis()));
    }

    private void sleepRandom(int min, int max) throws InterruptedException {
        Thread.sleep(ThreadLocalRandom.current().nextInt(min, max + 1));
    }

    @PreDestroy
    public void stop() {
        running = false;
    }

    public int getId() { return id; }
    public State getState() { return state; }
    public int getMeals() { return meals.get(); }
    public Set<Integer> getHeldForks() { return new TreeSet<>(heldForks); }
}