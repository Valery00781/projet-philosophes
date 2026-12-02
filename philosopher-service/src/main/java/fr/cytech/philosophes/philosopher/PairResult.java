package fr.cytech.philosophes.philosopher;

public enum PairResult {
    GRANTED,       // le superviseur a donné les deux fourchettes
    REFUSED,       // le superviseur a répondu : fourchettes occupées
    UNAVAILABLE    // pas de réponse exploitable (arrêté, lent, circuit ouvert) -> fallback
}