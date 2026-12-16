package simples.hilos.contadorpalabrasconcurrente;

import simples.hilos.contadorpalabrasconcurrente.modificación.ContadorGlobalConcurrente;

import java.util.HashMap;

/** Tarea para un hilo: cuenta palabras de documentos[desde, hasta). */
public class ContadorWorker implements Runnable {

    private final String[] documentos;   // compartido, pero SOLO LECTURA: es seguro
    private final int desde;
    private final int hasta;
    private final ContadorGlobal global; // compartido y mutable: protegido por synchronized
    private final ContadorGlobalConcurrente globalConcurrente;

    public ContadorWorker(String[] documentos, int desde, int hasta, ContadorGlobal global) {
        this.documentos = documentos;
        this.desde = desde;
        this.hasta = hasta;
        this.global = global;
        globalConcurrente = null;
    }

    public ContadorWorker(String[] documentos, int desde, int hasta, ContadorGlobalConcurrente globalConcurrente) {
        this.documentos = documentos;
        this.desde = desde;
        this.hasta = hasta;
        this.globalConcurrente = globalConcurrente;
        global = null;
    }

    @Override
    public void run() {
        // Mapa LOCAL: ningún otro hilo lo ve, asi que no necesita sincronización.
        HashMap<String, Integer> local = new HashMap<String, Integer>();

        for (int i = desde; i < hasta; i++) {
            String[] palabras = Normalizador.dividir(documentos[i]);
            for (String palabra : palabras) {
                local.merge(palabra, 1, Integer::sum);
            }
        }

        // Único punto de contacto con el estado compartido.
        if (global != null) {
            global.fusionar(local);
        } else {
            globalConcurrente.fusionar(local);
        }
    }
}
