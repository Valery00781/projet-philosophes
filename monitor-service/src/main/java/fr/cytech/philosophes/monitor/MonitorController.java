package fr.cytech.philosophes.monitor;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@RestController
public class MonitorController {

    private final MonitorService monitor;
    private final RestClient supervisor;

    public MonitorController(MonitorService monitor, RestClient.Builder builder,
                             @Value("${monitor.supervisor-url}") String supervisorUrl) {
        this.monitor = monitor;
        this.supervisor = builder.baseUrl(supervisorUrl).build();
    }

    @GetMapping("/etat")
    public List<PhilosopherState> etat() {
        return monitor.currentStates();
    }

    @GetMapping("/historique/{id}")
    public List<PhilosopherEvent> historique(@PathVariable int id) {
        return monitor.history(id);
    }

    // Relaie GET /forks du superviseur (liste vide s'il est arrêté)
    @GetMapping("/fourchettes")
    public Object fourchettes() {
        try {
            return supervisor.get().uri("/forks").retrieve().body(Object.class);
        } catch (RestClientException e) {
            return List.of();
        }
    }
}