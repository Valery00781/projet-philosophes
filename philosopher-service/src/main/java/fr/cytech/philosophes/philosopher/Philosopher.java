package fr.cytech.philosophes.philosopher;

import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;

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
    private final String mode;                    // "free" (section 1) ou "supervisor" (section 2)
    private final int thinkMin, thinkMax, eatMin, eatMax;
    private final long retryMs, pauseBetweenForksMs;
    private final LamportClock clock;
    private final EventPublisher publisher;
    private final SupervisorClient supervisor;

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
                       LamportClock clock,
                       EventPublisher publisher,
                       SupervisorClient supervisor) {
        this.id = id;
        this.n = n;
        this.mode = mode;
        this.thinkMin = thinkMin;
        this.thinkMax = thinkMax;
        this.eatMin = eatMin;
        this.eatMax = eatMax;
        this.retryMs = retryMs;
        this.pauseBetweenForksMs = pauseBetweenForksMs;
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

                if (useSupervisor()) {
                    acquire(leftFork());                // 1re fourchette
                    Thread.sleep(pauseBetweenForksMs);  // > 0 pour provoquer l'interblocage
                    acquire(rightFork());               // 2e fourchette (en gardant la 1re !)
                }

                state = State.EATING;
                emit(EventType.EATING);
                sleepRandom(eatMin, eatMax);

                meals.incrementAndGet();
                emit(EventType.DONE);                   // DONE avant de rendre les fourchettes

                if (useSupervisor()) {
                    release(rightFork());
                    release(leftFork());
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // Demande naïve : "elle est libre ?" puis "je la prends", et on recommence tant que c'est non
    private void acquire(int fork) throws InterruptedException {
        while (running) {
            try {
                if (supervisor.isAvailable(fork) && supervisor.take(fork, id)) {
                    heldForks.add(fork);
                    log.info("[P{}] a obtenu F{} (tient {})", id, fork, heldForks);
                    return;
                }
            } catch (RestClientException e) {
                log.warn("[P{}] superviseur injoignable : {}", id, e.getMessage());
            }
            Thread.sleep(retryMs);
        }
    }

    private void release(int fork) {
        try {
            supervisor.release(fork, id);
        } catch (RestClientException e) {
            log.warn("[P{}] impossible de rendre F{} : {}", id, fork, e.getMessage());
        }
        heldForks.remove(fork);
    }

    private boolean useSupervisor() {
        return "supervisor".equalsIgnoreCase(mode);
    }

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