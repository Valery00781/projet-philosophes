package fr.cytech.philosophes.monitor;

public record PhilosopherState(
        int philosopherId,
        String state,        // THINKING, HUNGRY ou EATING
        long lastClock,      // dernière horloge logique reçue
        long lastUpdateMs,
        int meals) {
}