package simples.hilos.estacionamientodecarros;

import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;

/**
 * Recurso compartido. TODO el estado mutable vive aqui y SOLO se toca
 * dentro de metodos synchronized, asi que hay un unico lock (this)
 * protegiendo todos los invariantes.
 */
public class Parking {

    private final int capacidad;

    // Plazas libres en orden FIFO: poll() saca la primera, offer() devuelve una.
    private final Queue<Integer> plazasLibres = new LinkedList<Integer>();

    // plaza -> matricula. TreeMap para que el toString salga ordenado por plaza.
    private final Map<Integer, String> ocupadas = new TreeMap<Integer, String>();

    private int atendidos = 0;
    private int rechazados = 0;

    public Parking(int capacidad) {
        this.capacidad = capacidad;
        for (int i = 1; i <= capacidad; i++) {
            plazasLibres.offer(i);
        }
    }

    /**
     * Intenta entrar. Espera como maximo maxEsperaMs.
     * Devuelve el numero de plaza, o -1 si se agoto la espera.
     */
    public synchronized int entrar(String matricula, long maxEsperaMs)
            throws InterruptedException {

        long limite = System.currentTimeMillis() + maxEsperaMs;

        // SIEMPRE while, nunca if: al despertar hay que re-comprobar la condicion
        // (otro coche pudo quedarse la plaza antes que nosotros, o fue un timeout).
        while (plazasLibres.isEmpty()) {
            long restante = limite - System.currentTimeMillis();
            if (restante <= 0) {
                return -1; // timeout
            }
            wait(restante); // suelta el lock mientras espera
        }

        int plaza = plazasLibres.poll();
        ocupadas.put(plaza, matricula);
        atendidos++;
        return plaza;
    }

    public synchronized void salir(int plaza) {
        String matricula = ocupadas.remove(plaza);
        if (matricula == null) {
            throw new IllegalStateException("La plaza " + plaza + " no estaba ocupada");
        }
        plazasLibres.offer(plaza);
        // notifyAll y no notify: los que esperan tienen timeouts distintos y
        // no controlamos cual despierta; que compitan y re-comprueben el while.
        notifyAll();
    }

    public synchronized void registrarRechazo() {
        rechazados++;
    }

    // Devuelve un String (inmutable) en vez de exponer las colecciones:
    // si devolviera 'ocupadas', el monitor la leeria SIN lock.
    public synchronized String estado() {
        return "Ocupadas " + ocupadas + " | Libres " + plazasLibres
                + " (" + ocupadas.size() + "/" + capacidad + ")";
    }

    public synchronized String resumen() {
        return "Atendidos: " + atendidos + " | Rechazados: " + rechazados;
    }
}
