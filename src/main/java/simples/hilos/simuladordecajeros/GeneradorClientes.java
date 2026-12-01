package simples.hilos.simuladordecajeros;

import java.util.Random;

/** Productor: crea clientes a intervalos aleatorios. Extiende Thread. */
public class GeneradorClientes extends Thread {

    private final ColaClientes cola;
    private final int totalClientes;
    private final Random random = new Random();

    public GeneradorClientes(ColaClientes cola, int totalClientes) {
        super("Generador");
        this.cola = cola;
        this.totalClientes = totalClientes;
    }

    @Override
    public void run() {
        System.out.println(Thread.currentThread().getName() + " GENERADOR");
        try {
            for (int i = 1; i <= totalClientes; i++) {
                Thread.sleep(100 + random.nextInt(300)); // 100-400 ms entre llegadas

                Cliente cliente = new Cliente(i, 500 + random.nextInt(1500)); // 500-2000 ms
                cola.agregar(cliente);
                System.out.println("[llega]   " + cliente);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // restauramos el estado de interrupcion
        } finally {
            // Pase lo que pase, cerramos la cola. Si no, los cajeros se quedarian
            // dormidos en wait() para siempre y el programa nunca terminaria.
            cola.cerrar();
        }
    }
}
