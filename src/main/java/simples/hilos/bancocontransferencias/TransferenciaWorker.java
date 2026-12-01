package simples.hilos.bancocontransferencias;

import java.util.Random;

/**
 * Tarea que ejecuta cada hilo: realiza un numero fijo de transferencias aleatorias.
 *
 * Los contadores NO necesitan ser volatile ni atomicos: solo este hilo los escribe
 * y el main los lee DESPUES de join(), que establece una relacion happens-before
 * (todo lo que hizo el hilo es visible para quien le hace join).
 */
public class TransferenciaWorker implements Runnable {

    private static final long MONTO_MAXIMO = 5000; // 50.00 en centavos

    private final Banco banco;
    private final int cantidadTransferencias;
    private final Random random = new Random();    // una instancia por hilo

    private int exitosas = 0;
    private int rechazadas = 0;

    public TransferenciaWorker(Banco banco, int cantidadTransferencias) {
        this.banco = banco;
        this.cantidadTransferencias = cantidadTransferencias;
    }

    @Override
    public void run() {
        int n = banco.getNumeroCuentas();

        for (int i = 0; i < cantidadTransferencias; i++) {
            int origen = random.nextInt(n);

            // Truco para elegir un destino distinto del origen sin reintentos:
            // sorteamos entre n-1 opciones y saltamos el hueco del origen.
            int destino = random.nextInt(n - 1);
            if (destino >= origen) {
                destino++;
            }

            long monto = 1 + random.nextInt((int) MONTO_MAXIMO);

            if (banco.transferir(origen, destino, monto)) {
                exitosas++;
            } else {
                rechazadas++;
            }
        }
    }

    public int getExitosas() {
        return exitosas;
    }

    public int getRechazadas() {
        return rechazadas;
    }
}
