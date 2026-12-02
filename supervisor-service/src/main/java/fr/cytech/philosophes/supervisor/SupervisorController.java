package fr.cytech.philosophes.supervisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/forks")
public class SupervisorController {

    private static final Logger log = LoggerFactory.getLogger(SupervisorController.class);
    private final ForkTable table;
    private final boolean lockEnabled;
    private final long slowMs;

    public SupervisorController(ForkTable table,
                                @Value("${supervisor.lock}") boolean lockEnabled,
                                @Value("${supervisor.slow-ms}") long slowMs) {
        this.table = table;
        this.lockEnabled = lockEnabled;
        this.slowMs = slowMs;
        log.info("[SUPERVISEUR] verrou {} | réponses retardées de {} ms",
                lockEnabled ? "ACTIVÉ (3.2)" : "DÉSACTIVÉ (3.1)", slowMs);
    }

    @GetMapping
    public List<Map<String, Object>> all() {
        List<Map<String, Object>> result = new ArrayList<>();
        for (int f = 0; f < table.size(); f++) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("fork", f);
            Integer h = table.holder(f);
            m.put("holder", h == null ? "libre" : h);
            result.add(m);
        }
        return result;
    }

    // ---------- Section 2 ----------

    @GetMapping("/{fork}/available")
    public boolean available(@PathVariable int fork) {
        return table.isAvailable(fork);
    }

    @PostMapping("/{fork}/take")
    public boolean take(@PathVariable int fork, @RequestParam int philosopher) {
        boolean ok = table.take(fork, philosopher);
        log.info("[SUPERVISEUR] P{} demande F{} -> {}", philosopher, fork, ok ? "ACCORDÉE" : "refusée");
        return ok;
    }

    @PostMapping("/{fork}/release")
    public void release(@PathVariable int fork, @RequestParam int philosopher) {
        Integer previous = table.release(fork, philosopher);
        if (previous == null || previous != philosopher) {
            log.warn("[SUPERVISEUR] INCOHÉRENCE : P{} rend F{} alors que le détenteur était {}",
                    philosopher, fork, previous == null ? "personne" : "P" + previous);
        } else {
            log.info("[SUPERVISEUR] P{} rend F{}", philosopher, fork);
        }
    }

    // ---------- Sections 3.1 / 3.2 ----------

    @PostMapping("/pair/take")
    public boolean takePair(@RequestParam int philosopher) throws InterruptedException {
        int left = philosopher, right = (philosopher + 1) % table.size();
        boolean ok = lockEnabled
                ? table.takeBothLocked(left, right, philosopher)
                : table.takeBothUnlocked(left, right, philosopher);
        log.info("[SUPERVISEUR] P{} demande F{}+F{} -> {}", philosopher, left, right, ok ? "ACCORDÉES" : "refusées");
        // Simule un superviseur lent / un réseau lent : la décision est prise, mais la réponse tarde
        if (slowMs > 0) {
            Thread.sleep(slowMs);
        }
        return ok;
    }

    @PostMapping("/pair/release")
    public void releasePair(@RequestParam int philosopher) {
        int left = philosopher, right = (philosopher + 1) % table.size();
        if (table.releaseBoth(left, right, philosopher)) {
            log.info("[SUPERVISEUR] P{} rend F{}+F{}", philosopher, left, right);
        } else {
            log.info("[SUPERVISEUR] P{} rend F{}+F{} : il ne les tenait pas (rien à faire)", philosopher, left, right);
        }
    }
}