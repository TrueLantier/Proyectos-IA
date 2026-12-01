package simples.hilos.contadorpalabrasconcurrente;

public class Main {

    public static void main(String[] args) {
        String[] documentos = Corpus.cargar(20000);
        int numHilos = 4;

        // --- Version secuencial (referencia) ---
        // OJO: llamamos run() directamente, NO start(): se ejecuta en el hilo main.
        ContadorGlobal secuencial = new ContadorGlobal();
        long inicio = System.nanoTime();
        new ContadorWorker(documentos, 0, documentos.length, secuencial).run();
        long msSecuencial = (System.nanoTime() - inicio) / 1000000;

        // --- Version concurrente ---
        ContadorGlobal concurrente = new ContadorGlobal();
        Thread[] hilos = new Thread[numHilos];
        int tamano = (documentos.length + numHilos - 1) / numHilos; // division con redondeo hacia arriba

        inicio = System.nanoTime();
        for (int h = 0; h < numHilos; h++) {
            int desde = h * tamano;
            int hasta = Math.min(desde + tamano, documentos.length);
            hilos[h] = new Thread(new ContadorWorker(documentos, desde, hasta, concurrente),
                    "worker-" + h);
            hilos[h].start();
        }

        // join(): main espera a cada hilo. Ademas garantiza que main VE lo que escribieron.
        for (int h = 0; h < numHilos; h++) {
            try {
                hilos[h].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Interrumpido mientras esperaba a " + hilos[h].getName());
                return;
            }
        }
        long msConcurrente = (System.nanoTime() - inicio) / 1000000;

        // --- Resultados ---
        System.out.println("Total de palabras:   " + concurrente.totalPalabras());
        System.out.println("Palabras distintas:  " + concurrente.palabrasDistintas());
        String[] top = concurrente.topN(5);
        for (int i = 0; i < top.length; i++) {
            System.out.println((i + 1) + ". " + top[i] + " -> " + concurrente.cantidadDe(top[i]));
        }
        System.out.println("Secuencial: " + msSecuencial + " ms | Concurrente: " + msConcurrente + " ms");
        System.out.println("Resultados identicos: " + secuencial.igualA(concurrente));
    }
}
