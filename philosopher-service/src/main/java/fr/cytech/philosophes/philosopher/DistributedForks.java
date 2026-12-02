package fr.cytech.philosophes.philosopher;

import com.fasterxml.jackson.databind.ObjectMapper;
import fr.cytech.philosophes.philosopher.ForkMessage.Type;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.ConsumerSeekAware;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class DistributedForks implements ConsumerSeekAware {

    private static final Logger log = LoggerFactory.getLogger(DistributedForks.class);
    public static final String TOPIC = "fork-messages";

    private final int id;
    private final int count;
    private final long startDelayMs;
    private final boolean globalOrder;
    private final long pauseBetweenForksMs;
    private final KafkaTemplate<String, ForkMessage> kafka;
    private final LamportClock clock;
    private final ObjectMapper mapper;

    // ===== Rôle PROPRIÉTAIRE de la fourchette F(id) =====
    private Integer holder = null;                           // qui tient F(id), null = libre
    private final Deque<Integer> queue = new ArrayDeque<>(); // file FIFO des demandeurs

    // ===== Rôle DEMANDEUR =====
    private final Map<Integer, CompletableFuture<Void>> pending = new ConcurrentHashMap<>();
    private final CountDownLatch ready = new CountDownLatch(1);
    private final AtomicBoolean started = new AtomicBoolean(false);

    public DistributedForks(@Value("${philosopher.id}") int id,
                            @Value("${philosopher.count}") int count,
                            @Value("${philosopher.start-delay-ms}") long startDelayMs,
                            @Value("${philosopher.global-order}") boolean globalOrder,
                            @Value("${philosopher.pause-between-forks-ms}") long pauseBetweenForksMs,
                            KafkaTemplate<String, ForkMessage> kafka,
                            LamportClock clock,
                            ObjectMapper mapper) {
        this.id = id;
        this.count = count;
        this.startDelayMs = startDelayMs;
        this.globalOrder = globalOrder;
        this.pauseBetweenForksMs = pauseBetweenForksMs;
        this.kafka = kafka;
        this.clock = clock;
        this.mapper = mapper;
    }

    // ---------------------------------------------------------------
    // Côté demandeur (appelé par le thread du philosophe)
    // ---------------------------------------------------------------
    public void acquire() throws InterruptedException {
        awaitStart();
        int left = id, right = (id + 1) % count;
        int first  = globalOrder ? Math.min(left, right) : left;
        int second = globalOrder ? Math.max(left, right) : right;

        request(first);
        if (pauseBetweenForksMs > 0) Thread.sleep(pauseBetweenForksMs);
        request(second);
        log.info("[P{}] a obtenu F{} puis F{} (horloge={})", id, first, second, clock.current());
    }

    public void release() {
        int left = id, right = (id + 1) % count;
        send(new ForkMessage(Type.RENDU, left,  id, -1, clock.tick()));
        send(new ForkMessage(Type.RENDU, right, id, -1, clock.tick()));
    }

    private void request(int fork) throws InterruptedException {
        CompletableFuture<Void> granted = new CompletableFuture<>();
        pending.put(fork, granted);                 // AVANT l'envoi : l'accord peut arriver très vite
        send(new ForkMessage(Type.DEMANDE, fork, id, -1, clock.tick()));
        while (true) {
            try {
                granted.get(5, TimeUnit.SECONDS);
                return;
            } catch (TimeoutException e) {
                log.warn("[P{}] toujours en attente de F{}", id, fork);
            } catch (ExecutionException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private void awaitStart() throws InterruptedException {
        if (started.compareAndSet(false, true)) {
            ready.await();                          // on attend d'écouter le topic
            log.info("[P{}] à l'écoute de {}, attente de {} ms que les autres soient prêts", id, TOPIC, startDelayMs);
            Thread.sleep(startDelayMs);
        }
    }

    // ---------------------------------------------------------------
    // Réception Kafka (un seul thread consommateur)
    // ---------------------------------------------------------------
    @KafkaListener(topics = TOPIC,
                   groupId = "forks-${philosopher.id}-${random.uuid}",
                   autoStartup = "#{'${philosopher.mode}' == 'distributed'}")
    public synchronized void onMessage(String json) {
        ForkMessage m;
        try {
            m = mapper.readValue(json, ForkMessage.class);   // JSON texte -> objet Java
        } catch (Exception e) {
            log.error("[P{}] message illisible ignoré : {}", id, json);
            return;
        }

        switch (m.type()) {
            case DEMANDE -> { if (m.fork() == id) { clock.receive(m.clock()); onRequest(m.from()); } }
            case RENDU   -> { if (m.fork() == id) { clock.receive(m.clock()); onRelease(m.from()); } }
            case ACCORD  -> {
                if (m.to() == id) {
                    clock.receive(m.clock());
                    CompletableFuture<Void> f = pending.remove(m.fork());
                    if (f != null) f.complete(null);
                }
            }
        }
    }

    private void onRequest(int from) {
        if (holder == null) {
            holder = from;
            grant(from);
        } else {
            queue.addLast(from);
            log.info("[F{}] tenue par P{} -> P{} mis en file {}", id, holder, from, queue);
        }
    }

    private void onRelease(int from) {
        if (!Integer.valueOf(from).equals(holder)) {
            log.warn("[F{}] RENDU de P{} ignoré (détenteur = {})", id, from, holder);
            return;                                 // seul le détenteur peut rendre
        }
        holder = queue.pollFirst();                 // FIFO : le plus ancien demandeur
        if (holder != null) grant(holder);
    }

    private void grant(int to) {
        send(new ForkMessage(Type.ACCORD, id, id, to, clock.tick()));
    }

    private void send(ForkMessage m) {
        kafka.send(TOPIC, String.valueOf(m.fork()), m);   // clé = fourchette -> ordre FIFO par fourchette
    }

    // Prêt quand Kafka nous a attribué les partitions
    @Override
    public void onPartitionsAssigned(Map<TopicPartition, Long> assignments, ConsumerSeekCallback callback) {
        ready.countDown();
    }

    // Pour l'endpoint /fork
    public synchronized Map<String, Object> ownedForkState() {
        return Map.of("fork", id,
                      "holder", holder == null ? "libre" : "P" + holder,
                      "queue", List.copyOf(queue));
    }
}