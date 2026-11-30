package simples.hilos.contadorpalabrasconcurrente;

import java.util.HashMap;

/** Tarea para un hilo: cuenta palabras de documentos[desde, hasta). */
public class ContadorWorker implements Runnable {

    private final String[] documentos;   // compartido, pero SOLO LECTURA: es seguro
    private final int desde;
    private final int hasta;
    private final ContadorGlobal global; // compartido y mutable: protegido por synchronized

    public ContadorWorker(String[] documentos, int desde, int hasta, ContadorGlobal global) {
        this.documentos = documentos;
        this.desde = desde;
        this.hasta = hasta;
        this.global = global;
    }

    @Override
    public void run() {
        // Mapa LOCAL: ningun otro hilo lo ve, asi que no necesita sincronizacion.
        HashMap<String, Integer> local = new HashMap<String, Integer>();

        for (int i = desde; i < hasta; i++) {
            String[] palabras = Normalizador.dividir(documentos[i]);
            for (int j = 0; j < palabras.length; j++) {
                String palabra = palabras[j];
                Integer actual = local.get(palabra);
                if (actual == null) {
                    local.put(palabra, 1);
                } else {
                    local.put(palabra, actual + 1);
                }
            }
        }

        // Unico punto de contacto con el estado compartido.
        global.fusionar(local);
    }
}
