package fr.cytech.philosophes.philosopher;

/**
 * Converti automatiquement en JSON :
 * {"philosopherId":2,"type":"EATING","logicalClock":7,"timestampMs":1764600000000}
 */
public record PhilosopherEvent(
        int philosopherId,
        EventType type,
        long logicalClock,   // horloge logique : 1, 2, 3... propre à CE philosophe
        long timestampMs     // heure réelle, seulement pour l'affichage
) {
}