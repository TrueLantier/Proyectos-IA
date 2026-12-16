package simples.hilos.contadorpalabrasconcurrente.modificación;

import simples.hilos.contadorpalabrasconcurrente.ContadorWorker;
import simples.hilos.contadorpalabrasconcurrente.Corpus;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

public class MainExecutor {
    static void main(String[] args) throws InterruptedException {
        String[] documentos = Corpus.cargar(20000);
        int numHilos = 4;

        // --- Secuencial (referencia) ---
        ContadorGlobalConcurrente secuencial = new ContadorGlobalConcurrente();
        long inicio = System.nanoTime();
        new ContadorWorker(documentos, 0, documentos.length, secuencial).run();
        long msSecuencial = (System.nanoTime() - inicio) / 1_000_000;

        // --- Concurrente con ExecutorService ---
        ContadorGlobalConcurrente concurrente = new ContadorGlobalConcurrente();
        int tamano = (documentos.length + numHilos - 1) / numHilos;

        ExecutorService pool = Executors.newFixedThreadPool(numHilos);
        long msConcurrente;
        try {
            List<Future<?>> futuros = new ArrayList<>(numHilos);
            inicio = System.nanoTime();
            for (int h = 0; h < numHilos; h++) {
                int desde = h * tamano;
                int hasta = Math.min(desde + tamano, documentos.length);
                if (desde >= hasta) continue;
                futuros.add(pool.submit(
                        new ContadorWorker(documentos, desde, hasta, concurrente)));
            }
            for (Future<?> f : futuros) {
                try {
                    f.get();          // bloquea como join(), pero además propaga excepciones
                } catch (ExecutionException ex) {
                    System.out.println("Fallo en una tarea: " + ex.getCause());
                    return;
                }
            }
            msConcurrente = (System.nanoTime() - inicio) / 1_000_000;
        } finally {
            pool.shutdown();          // liberación determinista del pool
        }

        // --- Resultados ---
        System.out.println("Total de palabras:   " + concurrente.totalPalabras());
        System.out.println("Palabras distintas:  " + concurrente.palabrasDistintas());
        String[] top = concurrente.topN(5);
        for (int i = 0; i < top.length; i++) {
            System.out.println((i + 1) + ". " + top[i] + " -> " + concurrente.cantidadDe(top[i]));
        }
        System.out.println("Secuencial: " + msSecuencial + " ms | Concurrente: " + msConcurrente + " ms");
        System.out.println("Resultados idénticos: " + secuencial.igualA(concurrente));
    }
}
