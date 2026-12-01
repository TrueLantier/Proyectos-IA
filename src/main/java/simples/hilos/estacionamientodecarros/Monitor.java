package simples.hilos.estacionamientodecarros;

/**
 * Hilo observador. Extiende Thread (en vez de Runnable) solo para que
 * veas las dos formas; ver seccion 5.
 */
public class Monitor extends Thread {

    private final Parking parking;

    public Monitor(Parking parking) {
        this.parking = parking;
    }

    @Override
    public void run() {
        try {
            while (!isInterrupted()) {
                System.out.println("[MONITOR] " + parking.estado());
                Thread.sleep(500);
            }
        } catch (InterruptedException e) {
            // Es la senal de parada: salimos del bucle de forma limpia.
        }
    }
}
