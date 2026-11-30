package simples.hilos.productorconsumidor;

import java.util.Random;

/** Saca pedidos del buffer hasta recibir el mensaje FIN. */
public class Consumidor extends Thread {

    private final BufferAcotado buffer;
    private final Random azar = new Random();

    // Igual que en Productor: un solo escritor, lectura tras join().
    private int consumidos = 0;

    public Consumidor(String nombre, BufferAcotado buffer) {
        super(nombre); // nombre del Thread, util en logs
        this.buffer = buffer;
    }

    @Override
    public void run() {
        System.out.println(getName() + " iniciando");
        try {
            while (true) {
                String pedido = buffer.tomar(); // puede bloquearse si esta vacio
                if (pedido.equals(BufferAcotado.FIN)) {
                    break; // me avisaron que no hay mas trabajo
                }
                consumidos++;
                // System.out.println("    [-] " + getName() + " proceso " + pedido);
                Thread.sleep(azar.nextInt(200)); // simula procesamiento (mas lento)
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("[!] " + getName() + " interrumpido");
        }
        System.out.println("    [xxx] " + getName() + " termina. Total: " + consumidos);
    }

    public int getConsumidos() {
        return consumidos;
    }
}
