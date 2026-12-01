package fr.cytech.philosophes.supervisor;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

class NaiveForkTableTest {

    // ---------- Comportement normal ----------

    @Test
    @DisplayName("Une fourchette libre peut être prise")
    void fourchetteLibre() {
        ForkTable table = new ForkTable(5, 0);
        assertTrue(table.take(1, 0));
        assertEquals(0, table.holder(1));
    }

    @Test
    @DisplayName("Une fourchette déjà prise est refusée")
    void fourchettePrise() {
        ForkTable table = new ForkTable(5, 0);
        table.take(1, 0);
        assertFalse(table.take(1, 1));
    }

    // ---------- Failles ----------

    @Test
    @DisplayName("FAILLE 1 – Condition de course : deux philosophes obtiennent la même fourchette")
    void faille_conditionDeCourse() throws Exception {
        ForkTable table = new ForkTable(5, 100);           // 100 ms entre "vérifier" et "affecter"
        CountDownLatch depart = new CountDownLatch(1);      // pour lancer les 2 threads au même instant
        ExecutorService pool = Executors.newFixedThreadPool(2);

        Future<Boolean> p0 = pool.submit(() -> { depart.await(); return table.take(1, 0); });
        Future<Boolean> p1 = pool.submit(() -> { depart.await(); return table.take(1, 1); });
        depart.countDown();

        boolean r0 = p0.get(), r1 = p1.get();
        pool.shutdown();

        assertTrue(r0 && r1, "Les deux philosophes ont reçu F1 : la section critique n'est pas protégée");
    }

    @Test
    @DisplayName("FAILLE 2 – Un philosophe peut rendre une fourchette qu'il ne possède pas")
    void faille_liberationParUnAutre() {
        ForkTable table = new ForkTable(5, 0);
        table.take(1, 0);            // P0 prend F1
        table.release(1, 3);         // P3 la "rend" à sa place : accepté !
        assertTrue(table.isAvailable(1));
        assertTrue(table.take(1, 2)); // P2 la prend alors que P0 croit toujours l'avoir
    }

    @Test
    @DisplayName("FAILLE 3 – Interblocage : chacun tient sa fourchette gauche et attend la droite")
    void faille_interblocage() {
        int n = 5;
        ForkTable table = new ForkTable(n, 0);
        for (int i = 0; i < n; i++) {
            assertTrue(table.take(i, i));                    // chacun prend sa gauche
        }
        for (int i = 0; i < n; i++) {
            assertFalse(table.isAvailable((i + 1) % n),      // personne ne peut avoir sa droite
                    "P" + i + " attend F" + ((i + 1) % n) + " pour toujours");
        }
        // Personne ne mange, donc personne ne rend sa fourchette : blocage définitif.
    }

    @Test
    @DisplayName("FAILLE 4 – La réponse 'disponible' peut être périmée au moment de prendre")
    void faille_reponsePerimee() {
        ForkTable table = new ForkTable(5, 0);
        assertTrue(table.isAvailable(2));   // P2 demande : "F2 est libre ?" -> oui
        table.take(2, 1);                   // entre-temps, P1 la prend
        assertFalse(table.take(2, 2));      // P2 tente de la prendre : refusé
    }
}