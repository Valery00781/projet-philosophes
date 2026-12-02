package fr.cytech.philosophes.philosopher;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class SupervisorClient {

    private final RestClient rest;

    public SupervisorClient(RestClient.Builder builder,
                            @Value("${philosopher.supervisor-url}") String supervisorUrl) {
        this.rest = builder.baseUrl(supervisorUrl).build();
    }

    // ---------- Section 2 ----------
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

    // ---------- Sections 3.1 / 3.2 ----------
    public boolean takePair(int philosopher) {
        Boolean ok = rest.post().uri("/forks/pair/take?philosopher={p}", philosopher)
                .retrieve().body(Boolean.class);
        return Boolean.TRUE.equals(ok);
    }

    public void releasePair(int philosopher) {
        rest.post().uri("/forks/pair/release?philosopher={p}", philosopher)
                .retrieve().toBodilessEntity();
    }
}