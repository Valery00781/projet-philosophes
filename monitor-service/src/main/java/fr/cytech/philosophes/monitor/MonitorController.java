package fr.cytech.philosophes.monitor;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class MonitorController {

    private final MonitorService monitor;

    public MonitorController(MonitorService monitor) {
        this.monitor = monitor;
    }

    // GET http://localhost:9000/etat
    @GetMapping("/etat")
    public List<PhilosopherState> etat() {
        return monitor.currentStates();
    }

    // GET http://localhost:9000/historique/2
    @GetMapping("/historique/{id}")
    public List<PhilosopherEvent> historique(@PathVariable int id) {
        return monitor.history(id);
    }
}