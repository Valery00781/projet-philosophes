package fr.cytech.philosophes.philosopher;

import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.atomic.AtomicInteger;

@Component
public class Philosopher {

    public enum State { THINKING, HUNGRY, EATING }

    private final int id;
    private final int thinkMin, thinkMax, eatMin, eatMax;
    private final LamportClock clock;
    private final EventPublisher publisher;

    private volatile State state = State.THINKING;   // volatile : lu par d'autres threads (/state)
    private volatile boolean running = true;
    private final AtomicInteger meals = new AtomicInteger();

    public Philosopher(@Value("${philosopher.id}") int id,
                       @Value("${philosopher.think-min-ms}") int thinkMin,
                       @Value("${philosopher.think-max-ms}") int thinkMax,
                       @Value("${philosopher.eat-min-ms}") int eatMin,
                       @Value("${philosopher.eat-max-ms}") int eatMax,
                       LamportClock clock,
                       EventPublisher publisher) {
        this.id = id;
        this.thinkMin = thinkMin;
        this.thinkMax = thinkMax;
        this.eatMin = eatMin;
        this.eatMax = eatMax;
        this.clock = clock;
        this.publisher = publisher;
    }

    // Démarre quand l'application est prête, dans un thread à part :
    // le serveur web reste disponible pendant que le philosophe "vit"
    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        new Thread(this::live, "philosopher-" + id).start();
    }

    private void live() {
        try {
            while (running) {
                state = State.THINKING;
                sleepRandom(thinkMin, thinkMax);

                state = State.HUNGRY;
                emit(EventType.HUNGRY);

                // Section 1 : aucune ressource partagée -> il mange immédiatement
                state = State.EATING;
                emit(EventType.EATING);
                sleepRandom(eatMin, eatMax);

                meals.incrementAndGet();
                emit(EventType.DONE);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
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
}