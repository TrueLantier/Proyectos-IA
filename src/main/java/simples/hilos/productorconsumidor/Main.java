package simples.hilos.productorconsumidor;

public class Main {
    public static void main(String[] args) throws InterruptedException {
        final int CAPACIDAD = 5;
        final int NUM_PRODUCTORES = 2;
        final int NUM_CONSUMIDORES = 3;
        final int ITEMS_POR_PRODUCTOR = 10;

        BufferAcotado buffer = new BufferAcotado(CAPACIDAD);

        // Productores: como son Runnable, hay que envolverlos en un Thread.
        Productor[] productores = new Productor[NUM_PRODUCTORES];
        Thread[] hilosProductores = new Thread[NUM_PRODUCTORES];
        for (int i = 0; i < NUM_PRODUCTORES; i++) {
            productores[i] = new Productor("P" + (i + 1), buffer, ITEMS_POR_PRODUCTOR);
            hilosProductores[i] = new Thread(productores[i], productores[i].getNombre());
        }

        // Consumidores: ya son Thread.
        Consumidor[] consumidores = new Consumidor[NUM_CONSUMIDORES];
        for (int i = 0; i < NUM_CONSUMIDORES; i++) {
            consumidores[i] = new Consumidor("C" + (i + 1), buffer);
        }

        // Arranque
        for (int i = 0; i < NUM_CONSUMIDORES; i++) consumidores[i].start();
        for (int i = 0; i < NUM_PRODUCTORES; i++) hilosProductores[i].start();

        // 1) Esperar a que TODOS los productores terminen.
        for (int i = 0; i < NUM_PRODUCTORES; i++) hilosProductores[i].join();

        // 2) Enviar exactamente un FIN por consumidor. Cada consumidor se detiene
        //    tras leer UNO, asi que ninguno se queda dormido para siempre.
        for (int i = 0; i < NUM_CONSUMIDORES; i++) buffer.poner(BufferAcotado.FIN);

        // 3) Esperar a los consumidores.
        for (int i = 0; i < NUM_CONSUMIDORES; i++) consumidores[i].join();

        // Verificacion. join() garantiza que vemos los valores finales de cada hilo.
        int totalProducido = 0;
        for (int i = 0; i < NUM_PRODUCTORES; i++) totalProducido += productores[i].getProducidos();
        int totalConsumido = 0;
        for (int i = 0; i < NUM_CONSUMIDORES; i++) totalConsumido += consumidores[i].getConsumidos();

        System.out.println("\n=== RESUMEN ===");
        System.out.println("Producido: " + totalProducido);
        System.out.println("Consumido: " + totalConsumido);
        System.out.println("Buffer final: " + buffer.getCantidad() + " elementos");
        System.out.println(totalProducido == totalConsumido ? "OK: coinciden" : "ERROR: hay perdida/duplicado");
    }
}
