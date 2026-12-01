package fr.cytech.philosophes.philosopher;

import org.springframework.stereotype.Component;

/**
 * Horloge logique de Lamport.
 * Section 1 : les philosophes ne se parlent pas, seul tick() sert (simple compteur).
 * Section 3.3 : receive() servira quand un philosophe recevra un message d'un autre.
 */
@Component
public class LamportClock {

    private long time = 0;

    // Événement local : on avance d'un cran
    public synchronized long tick() {
        return ++time;
    }

    // Réception d'un message horodaté : on se cale sur le plus grand, puis +1
    public synchronized long receive(long receivedTime) {
        time = Math.max(time, receivedTime) + 1;
        return time;
    }

    public synchronized long current() {
        return time;
    }
}