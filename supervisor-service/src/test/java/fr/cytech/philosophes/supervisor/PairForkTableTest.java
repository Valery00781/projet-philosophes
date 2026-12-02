package fr.cytech.philosophes.supervisor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicIntegerArray;

import static org.junit.jupiter.api.Assertions.*;

class PairForkTableTest {

    // P1 veut F1+F2, P2 veut F2+F3 : ils partagent F2. Les deux demandent au même instant.
    private boolean[] deuxVoisinsEnMemeTemps(ForkTable table, boolean locked) throws Exception {
        CountDownLatch depart = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<Boolean> p1 = pool.submit(() -> {
            depart.await();
            return locked ? table.takeBothLocked(1, 2, 1) : table.takeBothUnlocked(1, 2, 1);
        });
        Future<Boolean> p2 = pool.submit(() -> {
            depart.await();
            return locked ? table.takeBothLocked(2, 3, 2) : table.takeBothUnlocked(2, 3, 2);
        });
        depart.countDown();
        boolean[] r = {p1.get(), p2.get()};
        pool.shutdown();
        return r;
    }

    @Test
    @DisplayName("3.1 FAILLE – Sans verrou, deux voisins obtiennent tous les deux leur paire (F2 partagée)")
    void sansVerrou_conditionDeCourse() throws Exception {
        ForkTable table = new ForkTable(5, 100);
        boolean[] r = deuxVoisinsEnMemeTemps(table, false);
        assertTrue(r[0] && r[1], "P1 et P2 mangent ensemble alors qu'ils partagent F2");
    }

    @Test
    @DisplayName("3.2 CORRECTION – Avec verrou, un seul des deux voisins obtient sa paire")
    void avecVerrou_unSeulGagnant() throws Exception {
        ForkTable table = new ForkTable(5, 100);
        boolean[] r = deuxVoisinsEnMemeTemps(table, true);
        assertTrue(r[0] ^ r[1], "exactement un des deux doit obtenir ses fourchettes");
    }

    @Test
    @DisplayName("3.2 – Test de charge : 5 philosophes x 500 tentatives, jamais deux sur une même fourchette")
    void avecVerrou_testDeCharge() throws Exception {
        int n = 5;
        ForkTable table = new ForkTable(n, 0);
        AtomicIntegerArray utilisateurs = new AtomicIntegerArray(n); // nb de mangeurs par fourchette
        AtomicBoolean violation = new AtomicBoolean(false);
        ExecutorService pool = Executors.newFixedThreadPool(n);
        List<Future<?>> taches = new ArrayList<>();

        for (int p = 0; p < n; p++) {
            final int id = p, left = p, right = (p + 1) % n;
            taches.add(pool.submit(() -> {
                for (int essai = 0; essai < 500; essai++) {
                    if (table.takeBothLocked(left, right, id)) {
                        if (utilisateurs.incrementAndGet(left) > 1 || utilisateurs.incrementAndGet(right) > 1) {
                            violation.set(true);
                        }
                        utilisateurs.decrementAndGet(left);
                        utilisateurs.decrementAndGet(right);
                        table.releaseBoth(left, right, id);
                    }
                }
            }));
        }
        for (Future<?> t : taches) t.get();
        pool.shutdown();

        assertFalse(violation.get(), "une fourchette a été utilisée par deux philosophes en même temps");
    }

    @Test
    @DisplayName("3.2 – Plus d'interblocage : personne ne garde une seule fourchette")
    void avecVerrou_pasDInterblocage() {
        int n = 5;
        ForkTable table = new ForkTable(n, 0);
        int mangent = 0;
        for (int p = 0; p < n; p++) {
            if (table.takeBothLocked(p, (p + 1) % n, p)) mangent++;
        }
        assertTrue(mangent >= 1, "au moins un philosophe peut toujours manger");
        for (int p = 0; p < n; p++) {
            boolean tientGauche = Integer.valueOf(p).equals(table.holder(p));
            boolean tientDroite = Integer.valueOf(p).equals(table.holder((p + 1) % n));
            assertEquals(tientGauche, tientDroite, "P" + p + " tient une seule fourchette : attente en tenant");
        }
    }

    @Test
    @DisplayName("3.2 – On ne peut plus rendre des fourchettes qu'on ne tient pas")
    void avecVerrou_liberationControlee() {
        ForkTable table = new ForkTable(5, 0);
        table.takeBothLocked(1, 2, 1);
        assertFalse(table.releaseBoth(1, 2, 3));      // P3 essaie de rendre à la place de P1 : refusé
        assertEquals(1, table.holder(1));
        assertTrue(table.releaseBoth(1, 2, 1));       // P1 rend : accepté
        assertTrue(table.isAvailable(1) && table.isAvailable(2));
    }
}