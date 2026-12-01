package simples.hilos.productorconsumidor;

import java.util.Random;

/** Genera 'totalItems' pedidos y los deposita en el buffer. */
public class Productor implements Runnable {

    private final String nombre;
    private final BufferAcotado buffer;
    private final int totalItems;
    private final Random azar = new Random();

    // Solo lo escribe este hilo; el main lo lee DESPUES de join().
    private int producidos = 0;

    public Productor(String nombre, BufferAcotado buffer, int totalItems) {
        this.nombre = nombre;
        this.buffer = buffer;
        this.totalItems = totalItems;
    }

    @Override
    public void run() {
        System.out.println(nombre + " iniciando");
        try {
            for (int i = 1; i <= totalItems; i++) {
                String pedido = nombre + "-pedido" + i;
                buffer.poner(pedido); // puede bloquearse si esta lleno
                producidos++;
                // System.out.println("[+] " + nombre + " produjo " + pedido);
                Thread.sleep(azar.nextInt(100)); // simula tiempo de generacion
            }
        } catch (InterruptedException e) {
            // Buena practica: restaurar el flag de interrupcion y salir.
            Thread.currentThread().interrupt();
            System.out.println("[!] " + nombre + " interrumpido");
        }
        System.out.println("[xxx] " + nombre + " termina. Total: " + producidos);
    }

    public int getProducidos() {
        return producidos;
    }

    public String getNombre() {
        return nombre;
    }
}
