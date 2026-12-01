package fr.cytech.philosophes.monitor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class MonitorService {

    private static final Logger log = LoggerFactory.getLogger(MonitorService.class);

    private final Map<Integer, PhilosopherState> states = new TreeMap<>();
    private final Map<Integer, List<PhilosopherEvent>> history = new HashMap<>();

    // groupId aléatoire à chaque démarrage -> le moniteur relit le topic depuis le début
    // (auto-offset-reset: earliest) et reconstruit tout l'historique après un redémarrage
    @KafkaListener(topics = "philo-events", groupId = "monitor-${random.uuid}")
    public synchronized void onEvent(PhilosopherEvent e) {
        int id = e.philosopherId();
        PhilosopherState old = states.get(id);

        // Horloge revenue à 1 = le philosophe a redémarré : on repart de zéro pour lui
        if (old != null && e.logicalClock() == 1) {
            log.info("[MONITOR] P{} a redémarré", id);
            old = null;
            history.remove(id);
        }

        long lastClock = (old == null) ? 0 : old.lastClock();

        // Horloge plus petite ou égale = événement déjà vu ou arrivé trop tard : on l'ignore
        if (e.logicalClock() <= lastClock) {
            log.warn("[MONITOR] P{} : événement ancien ignoré (horloge {} <= {})", id, e.logicalClock(), lastClock);
            return;
        }
        // Saut d'horloge = des événements manquent
        if (old != null && e.logicalClock() != lastClock + 1) {
            log.warn("[MONITOR] P{} : {} événement(s) manquant(s)", id, e.logicalClock() - lastClock - 1);
        }

        history.computeIfAbsent(id, k -> new ArrayList<>()).add(e);

        String state = switch (e.type()) {
            case HUNGRY -> "HUNGRY";
            case EATING -> "EATING";
            case DONE -> "THINKING";
        };
        int meals = (old == null ? 0 : old.meals()) + (e.type() == EventType.DONE ? 1 : 0);
        states.put(id, new PhilosopherState(id, state, e.logicalClock(), e.timestampMs(), meals));
    }

    public synchronized List<PhilosopherState> currentStates() {
        return new ArrayList<>(states.values());
    }

    // Historique trié par horloge logique
    public synchronized List<PhilosopherEvent> history(int id) {
        List<PhilosopherEvent> list = new ArrayList<>(history.getOrDefault(id, List.of()));
        list.sort(Comparator.comparingLong(PhilosopherEvent::logicalClock));
        return list;
    }
}