package simples.hilos.simuladordecajeros;

/** Consumidor: atiende clientes hasta que la cola se cierre y se vacie. */
public class Cajero implements Runnable {

    private final int numero;
    private final ColaClientes cola;

    // Estadisticas PRIVADAS: solo este hilo las escribe, asi que no necesitan
    // synchronized. El main las lee despues de join(), que establece una relacion
    // happens-before: todo lo escrito por el hilo es visible tras el join.
    private int clientesAtendidos = 0;
    private long tiempoOcupadoMs = 0;
    private long esperaAcumuladaClientesMs = 0;

    public Cajero(int numero, ColaClientes cola) {
        this.numero = numero;
        this.cola = cola;
    }

    @Override
    public void run() {
        System.out.println(Thread.currentThread().getName() + " iniciando");
        try {
            Cliente cliente = cola.tomar();
            while (cliente != null) {
                long espera = System.currentTimeMillis() - cliente.getLlegadaMs();
                esperaAcumuladaClientesMs += espera;

                System.out.println("[cajero " + numero + "] atiende a " + cliente
                        + " (espero " + espera + " ms)");

                Thread.sleep(cliente.getDuracionAtencionMs()); // simula la atencion

                tiempoOcupadoMs += cliente.getDuracionAtencionMs();
                clientesAtendidos++;

                cliente = cola.tomar();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        System.out.println("[cajero " + numero + "] cierra su ventanilla");
    }

    public int getNumero() {
        return numero;
    }

    public int getClientesAtendidos() {
        return clientesAtendidos;
    }

    public long getTiempoOcupadoMs() {
        return tiempoOcupadoMs;
    }

    public long getEsperaAcumuladaClientesMs() {
        return esperaAcumuladaClientesMs;
    }
}
