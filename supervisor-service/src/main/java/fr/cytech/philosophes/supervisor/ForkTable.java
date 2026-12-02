package fr.cytech.philosophes.supervisor;

/**
 * Table des fourchettes. holders[f] = id du philosophe qui tient f, ou null.
 *
 * Section 2   : take() / release()            -> une fourchette à la fois, naïf
 * Section 3.1 : takeBothUnlocked()            -> les deux d'un coup, MAIS sans verrou
 * Section 3.2 : takeBothLocked() / releaseBoth() -> les deux d'un coup, AVEC verrou (synchronized)
 */
public class ForkTable {

    private final Integer[] holders;
    private final long naiveDelayMs;   // pause entre "vérifier" et "affecter", pour rendre les courses visibles

    public ForkTable(int nbForks, long naiveDelayMs) {
        this.holders = new Integer[nbForks];
        this.naiveDelayMs = naiveDelayMs;
    }

    public int size() {
        return holders.length;
    }

    // Lectures protégées : on lit toujours une valeur à jour
    public synchronized boolean isAvailable(int fork) {
        return holders[fork] == null;
    }

    public synchronized Integer holder(int fork) {
        return holders[fork];
    }

    // ===================== Section 2 : naïf, une fourchette à la fois =====================

    public boolean take(int fork, int philosopher) {
        if (holders[fork] == null) {
            pause();
            holders[fork] = philosopher;
            return true;
        }
        return false;
    }

    public Integer release(int fork, int philosopher) {
        Integer previous = holders[fork];
        holders[fork] = null;
        return previous;
    }

    // ===================== Section 3.1 : les deux d'un coup, SANS verrou =====================

    public boolean takeBothUnlocked(int left, int right, int philosopher) {
        if (holders[left] == null && holders[right] == null) {   // vérifier
            pause();                                              // <- un autre thread peut passer ici
            holders[left] = philosopher;                          // réserver
            holders[right] = philosopher;
            return true;
        }
        return false;
    }

    // ===================== Section 3.2 : les deux d'un coup, AVEC verrou =====================

    /**
     * synchronized = un seul thread à la fois dans les méthodes synchronized de CET objet.
     * "vérifier + réserver" devient indivisible : personne ne peut s'intercaler entre les deux.
     */
    public synchronized boolean takeBothLocked(int left, int right, int philosopher) {
        if (holders[left] == null && holders[right] == null) {
            pause();                                              // même avec la pause, personne ne passe
            holders[left] = philosopher;
            holders[right] = philosopher;
            return true;
        }
        return false;
    }

    // Rend les deux fourchettes SEULEMENT si c'est bien ce philosophe qui les tient
    public synchronized boolean releaseBoth(int left, int right, int philosopher) {
        Integer l = holders[left], r = holders[right];
        if (l != null && l == philosopher && r != null && r == philosopher) {
            holders[left] = null;
            holders[right] = null;
            return true;
        }
        return false;
    }

    private void pause() {
        if (naiveDelayMs <= 0) return;
        try {
            Thread.sleep(naiveDelayMs);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}