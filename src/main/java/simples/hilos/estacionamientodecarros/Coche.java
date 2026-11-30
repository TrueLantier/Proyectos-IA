package simples.hilos.estacionamientodecarros;

import java.util.Random;

/**
 * Un coche es una TAREA (Runnable): describe que hay que hacer,
 * no como se ejecuta. El hilo lo crea quien lo use.
 */
public class Coche implements Runnable {

    private static final long ESPERA_MAX_MS = 2000;

    private final String matricula;
    private final Parking parking;
    private final Random azar = new Random(); // uno por coche: sin compartir estado

    public Coche(String matricula, Parking parking) {
        this.matricula = matricula;
        this.parking = parking;
    }

    @Override
    public void run() {
        int plaza = -1;
        try {
            Thread.sleep(azar.nextInt(1500)); // hora de llegada

            plaza = parking.entrar(matricula, ESPERA_MAX_MS);
            if (plaza == -1) {
                System.out.println(matricula + " se cansa de esperar y se va");
                parking.registrarRechazo();
                return;
            }

            System.out.println(matricula + " aparca en la plaza " + plaza);
            Thread.sleep(1000 + azar.nextInt(2000)); // tiempo estacionado

        } catch (InterruptedException e) {
            // Restauramos el flag: quien nos interrumpio querra saberlo.
            Thread.currentThread().interrupt();
        } finally {
            // finally garantiza liberar la plaza aunque nos interrumpan
            // mientras estamos estacionados. Sin esto, la plaza se "pierde".
            if (plaza != -1) {
                parking.salir(plaza);
                System.out.println(matricula + " sale de la plaza " + plaza);
            }
        }
    }
}
