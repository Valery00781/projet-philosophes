package fr.cytech.philosophes.philosopher;

public record ForkMessage(Type type, int fork, int from, int to, long clock) {
    public enum Type { DEMANDE, ACCORD, RENDU }
}