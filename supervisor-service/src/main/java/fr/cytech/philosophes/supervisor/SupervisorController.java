package fr.cytech.philosophes.supervisor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    public SupervisorController(ForkTable table) {
        this.table = table;
    }

    // GET /forks -> état de toutes les fourchettes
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

    // GET /forks/2/available -> true / false
    @GetMapping("/{fork}/available")
    public boolean available(@PathVariable int fork) {
        return table.isAvailable(fork);
    }

    // POST /forks/2/take?philosopher=1 -> true si attribuée
    @PostMapping("/{fork}/take")
    public boolean take(@PathVariable int fork, @RequestParam int philosopher) {
        boolean ok = table.take(fork, philosopher);
        log.info("[SUPERVISEUR] P{} demande F{} -> {}", philosopher, fork, ok ? "ACCORDÉE" : "refusée");
        return ok;
    }

    // POST /forks/2/release?philosopher=1
    @PostMapping("/{fork}/release")
    public void release(@PathVariable int fork, @RequestParam int philosopher) {
        Integer previous = table.release(fork, philosopher);
        if (previous == null || previous != philosopher) {
            // Le superviseur naïf ne bloque rien, mais on trace l'incohérence pour la mettre en évidence
            log.warn("[SUPERVISEUR] INCOHÉRENCE : P{} rend F{} alors que le détenteur était {}",
                    philosopher, fork, previous == null ? "personne" : "P" + previous);
        } else {
            log.info("[SUPERVISEUR] P{} rend F{}", philosopher, fork);
        }
    }
}