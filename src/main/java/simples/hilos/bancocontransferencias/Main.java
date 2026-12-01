package simples.hilos.bancocontransferencias;

public class Main {

    private static final int NUM_CUENTAS = 5;
    private static final long SALDO_INICIAL = 100000;   // 1000.00
    private static final int NUM_HILOS = 8;
    private static final int TRANSFERENCIAS_POR_HILO = 20000;

    public static void main(String[] args) throws InterruptedException {
        Banco banco = new Banco(NUM_CUENTAS, SALDO_INICIAL);
        long totalAntes = banco.saldoTotal();

        TransferenciaWorker[] workers = new TransferenciaWorker[NUM_HILOS];
        Thread[] hilos = new Thread[NUM_HILOS];

        // Primero creamos todos, luego arrancamos: asi empiezan casi a la vez.
        for (int i = 0; i < NUM_HILOS; i++) {
            workers[i] = new TransferenciaWorker(banco, TRANSFERENCIAS_POR_HILO);
            hilos[i] = new Thread(workers[i], "worker-" + i);
        }
        for (int i = 0; i < NUM_HILOS; i++) {
            hilos[i].start();
        }

        // Esperamos a que todos terminen. Si hubiera deadlock, el programa
        // se quedaria colgado justo aqui.
        for (int i = 0; i < NUM_HILOS; i++) {
            hilos[i].join();
        }

        int exitosas = 0;
        int rechazadas = 0;
        for (int i = 0; i < NUM_HILOS; i++) {
            exitosas += workers[i].getExitosas();
            rechazadas += workers[i].getRechazadas();
        }

        long totalDespues = banco.saldoTotal();

        System.out.println("Transferencias exitosas:  " + exitosas);
        System.out.println("Transferencias rechazadas: " + rechazadas);
        System.out.println("Total antes:   " + formatear(totalAntes));
        System.out.println("Total despues: " + formatear(totalDespues));
        System.out.println(totalAntes == totalDespues
                ? "OK: el dinero total se conserva."
                : "ERROR: se perdio o creo dinero (condicion de carrera).");
    }

    private static String formatear(long centavos) {
        return (centavos / 100) + "." + String.format("%02d", centavos % 100);
    }
}
