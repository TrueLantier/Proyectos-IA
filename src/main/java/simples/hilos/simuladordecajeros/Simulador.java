package simples.hilos.simuladordecajeros;

public class Simulador {
    static void main(String[] args) {
        int numCajeros = 3;
        int totalClientes = 15;

        ColaClientes cola = new ColaClientes();

        // Un Runnable no es un hilo: hay que envolverlo en un Thread.
        Cajero[] cajeros = new Cajero[numCajeros];
        Thread[] hilosCajeros = new Thread[numCajeros];
        for (int i = 0; i < numCajeros; i++) {
            cajeros[i] = new Cajero(i + 1, cola);
            hilosCajeros[i] = new Thread(cajeros[i], "Cajero-" + (i + 1));
        }

        GeneradorClientes generador = new GeneradorClientes(cola, totalClientes);

        long inicio = System.currentTimeMillis();

        // Arrancamos todos los hilos.
        for (int i = 0; i < numCajeros; i++) {
            hilosCajeros[i].start();
        }
        generador.start();

        // Esperamos a que todos terminen. Sin join() el main reportaria
        // antes de que acabe la simulacion.
        try {
            generador.join();
            for (int i = 0; i < numCajeros; i++) {
                hilosCajeros[i].join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Simulacion interrumpida");
            return;
        }

        long duracionTotalMs = System.currentTimeMillis() - inicio;
        imprimirReporte(cajeros, duracionTotalMs);
    }

    private static void imprimirReporte(Cajero[] cajeros, long duracionTotalMs) {
        System.out.println();
        System.out.println("===== REPORTE FINAL =====");
        System.out.println("Duracion total: " + duracionTotalMs + " ms");

        int totalAtendidos = 0;
        long esperaTotalMs = 0;

        for (int i = 0; i < cajeros.length; i++) {
            Cajero c = cajeros[i];
            double ocupacion = 100.0 * c.getTiempoOcupadoMs() / duracionTotalMs;
            System.out.printf("Cajero %d: %d clientes, ocupacion %.1f%%%n",
                    c.getNumero(), c.getClientesAtendidos(), ocupacion);

            totalAtendidos += c.getClientesAtendidos();
            esperaTotalMs += c.getEsperaAcumuladaClientesMs();
        }

        if (totalAtendidos > 0) {
            System.out.printf("Espera promedio: %.1f ms (%d clientes)%n",
                    (double) esperaTotalMs / totalAtendidos, totalAtendidos);
        }
    }
}
