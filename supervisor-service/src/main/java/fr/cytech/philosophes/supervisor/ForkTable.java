package fr.cytech.philosophes.supervisor;

/**
 * Table des fourchettes – VERSION NAÏVE (section 2).
 * holders[f] = id du philosophe qui tient la fourchette f, ou null si elle est libre.
 *
 * Failles volontaires :
 *  - take() fait "vérifier PUIS affecter" sans verrou -> condition de course ;
 *  - release() ne vérifie pas que c'est bien le détenteur qui rend ;
 *  - aucune notion de "les deux fourchettes ensemble" -> interblocage possible ;
 *  - tableau non protégé : les threads peuvent même voir des valeurs périmées.
 */
public class ForkTable {

    private final Integer[] holders;
    private final long naiveDelayMs;   // pause entre la vérification et l'affectation (pour rendre la faille visible)

    public ForkTable(int nbForks, long naiveDelayMs) {
        this.holders = new Integer[nbForks];
        this.naiveDelayMs = naiveDelayMs;
    }

    public int size() {
        return holders.length;
    }

    public boolean isAvailable(int fork) {
        return holders[fork] == null;
    }

    public boolean take(int fork, int philosopher) {
        if (holders[fork] == null) {          // 1. vérifier
            pause();                           //    (fenêtre pendant laquelle un autre thread peut passer)
            holders[fork] = philosopher;       // 2. affecter
            return true;
        }
        return false;
    }

    // Renvoie l'ancien détenteur (pour pouvoir signaler une incohérence dans les logs)
    public Integer release(int fork, int philosopher) {
        Integer previous = holders[fork];
        holders[fork] = null;                  // aucun contrôle : n'importe qui peut rendre
        return previous;
    }

    public Integer holder(int fork) {
        return holders[fork];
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