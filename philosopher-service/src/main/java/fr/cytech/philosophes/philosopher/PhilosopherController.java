package fr.cytech.philosophes.philosopher;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class PhilosopherController {

    private final Philosopher philosopher;
    private final LamportClock clock;

    public PhilosopherController(Philosopher philosopher, LamportClock clock) {
        this.philosopher = philosopher;
        this.clock = clock;
    }

    @GetMapping("/state")
    public Map<String, Object> state() {
        return Map.of(
                "id", philosopher.getId(),
                "state", philosopher.getState(),
                "meals", philosopher.getMeals(),
                "heldForks", philosopher.getHeldForks(),
                "logicalClock", clock.current());
    }
}