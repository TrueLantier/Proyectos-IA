package simples.hilos.estacionamientodecarros;

public class Main {

    public static void main(String[] args) throws InterruptedException {
        Parking parking = new Parking(3);

        Monitor monitor = new Monitor(parking);
        monitor.start();

        int totalCoches = 8;
        Thread[] hilos = new Thread[totalCoches];
        for (int i = 0; i < totalCoches; i++) {
            Coche coche = new Coche("CAR-" + (i + 1), parking);
            hilos[i] = new Thread(coche);
            hilos[i].start();
        }

        // join: esperamos a que TODOS los coches terminen.
        for (int i = 0; i < totalCoches; i++) {
            hilos[i].join();
        }

        // Parada del monitor SIN volatile: interrupt() despierta su sleep().
        monitor.interrupt();
        monitor.join();

        System.out.println(parking.resumen());
    }
}
