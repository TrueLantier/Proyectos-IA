# Simulador de cajeros con cola de clientes

Como dejaste el foco sin rellenar, lo interpreto como **colecciones + hilos** (`Thread`, `Runnable`, `synchronized`, `wait()`/`notifyAll()`, `join()`). No hay IO de archivos. Sobre generics: solo se *consumen* (`Queue<Cliente>`), no se define ninguna clase genérica.

---

## 1. DESCRIPCIÓN

Un banco abre con varios cajeros que atienden en paralelo. Un hilo generador va "llegando" clientes a intervalos aleatorios y los mete en **una única cola compartida**. Cada cajero es un hilo que toma al siguiente cliente, tarda un tiempo simulado en atenderlo y al final se imprime un reporte con tiempos de espera y ocupación de cada cajero.

## 2. REQUISITOS FUNCIONALES

- Configurar número de cajeros y total de clientes a generar.
- Los clientes llegan a intervalos aleatorios (100-400 ms) y cada uno requiere un tiempo de atención aleatorio (500-2000 ms).
- Todos los cajeros comparten la misma cola, en orden de llegada (FIFO).
- Un cajero sin trabajo **espera sin consumir CPU** hasta que llegue alguien.
- Al terminar de llegar todos los clientes, los cajeros acaban cuando la cola se vacía.
- Reporte final: clientes atendidos por cajero, porcentaje de ocupación y espera promedio de los clientes.

## 3. PISTA DE ARQUITECTURA (intenta adivinarla antes de seguir)

Piezas que tiene la solución, sin decirte qué hace cada una:

- Una clase de **dato** que representa lo que viaja por la cola.
- Una clase **monitor** que encapsula la colección y es la única que conoce la sincronización.
- Un hilo **productor** que `extends Thread`.
- Una tarea **consumidora** que `implements Runnable`.
- Una clase con el `main` que orquesta, espera a todos y reporta.

Preguntas para guiar tu diseño:

1. ¿Qué pasa si el generador termina y un cajero está dormido en `wait()`? ¿Quién lo despierta y cómo sabe que ya no vendrán más clientes?
2. Sin `volatile`, ¿dónde guardarías la señal de "ya no hay más clientes" para que todos los hilos la vean de forma segura?
3. Cada cajero lleva sus propias estadísticas. ¿Necesitan `synchronized`? ¿Qué garantiza que el `main` lea valores correctos al final?

Intenta responder antes de bajar a la sección 4.

## 4. CÓDIGO COMPLETO

**Cliente.java**
```java
/**
 * Dato inmutable que viaja por la cola. Es inmutable (todo final) a proposito:
 * pasa de un hilo a otro y asi nadie puede modificarlo a destiempo.
 */
public class Cliente {

    private final int id;
    private final int duracionAtencionMs;
    private final long llegadaMs; // instante en que se creo (entra a la cola)

    public Cliente(int id, int duracionAtencionMs) {
        this.id = id;
        this.duracionAtencionMs = duracionAtencionMs;
        this.llegadaMs = System.currentTimeMillis();
    }

    public int getId() {
        return id;
    }

    public int getDuracionAtencionMs() {
        return duracionAtencionMs;
    }

    public long getLlegadaMs() {
        return llegadaMs;
    }

    @Override
    public String toString() {
        return "Cliente#" + id;
    }
}
```

**ColaClientes.java**
```java
import java.util.LinkedList;
import java.util.Queue;

/**
 * Monitor: encapsula la cola y TODA la sincronizacion.
 * Ni el generador ni los cajeros usan synchronized/wait/notify directamente;
 * solo llaman a estos metodos. Asi la logica delicada vive en un solo lugar.
 */
public class ColaClientes {

    // Declaramos con la interfaz (Queue) y no con la clase concreta.
    private final Queue<Cliente> clientes = new LinkedList<Cliente>();

    // Sin volatile: este flag solo se lee y escribe dentro de metodos
    // synchronized, y eso ya garantiza visibilidad entre hilos.
    private boolean cerrada = false;

    /** Lo llama el generador. Encola y despierta a los cajeros dormidos. */
    public synchronized void agregar(Cliente cliente) {
        if (cerrada) {
            throw new IllegalStateException("La cola ya esta cerrada");
        }
        clientes.offer(cliente);
        notifyAll(); // puede haber varios cajeros esperando
    }

    /**
     * Lo llaman los cajeros. Bloquea mientras no haya nadie y la cola siga abierta.
     * Devuelve null cuando la cola esta cerrada Y vacia: senal de "ya puedes irte".
     */
    public synchronized Cliente tomar() throws InterruptedException {
        // while y no if: al despertar hay que RE-comprobar la condicion,
        // porque otro cajero pudo haberse llevado al cliente primero.
        while (clientes.isEmpty() && !cerrada) {
            wait();
        }
        return clientes.poll(); // null si esta vacia (caso: cerrada y vacia)
    }

    /** Lo llama el generador al terminar. Despierta a todos para que vean el cierre. */
    public synchronized void cerrar() {
        cerrada = true;
        notifyAll();
    }
}
```

**GeneradorClientes.java**
```java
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
```

**Cajero.java**
```java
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
```

**Simulador.java**
```java
public class Simulador {

    public static void main(String[] args) {
        int numCajeros = 3;
        int totalClientes = 15;

        ColaClientes cola = new ColaClientes();

        // Un Runnable no es un hilo: hay que envolverlo en un Thread.
        Cajero[] cajeros = new Cajero[numCajeros];
        Thread[] hilosCajeros = new Thread[numCajeros];
        for (int i = 0; i < numCajeros; i++) {
            cajeros[i] = new Cajero(i + 1, cola);
            hilosCajeros[i] = new Thread(cajeros[i], "Cajero-" + (i + 1));
        }

        GeneradorClientes generador = new GeneradorClientes(cola, totalClientes);

        long inicio = System.currentTimeMillis();

        // Arrancamos todos los hilos.
        for (int i = 0; i < numCajeros; i++) {
            hilosCajeros[i].start();
        }
        generador.start();

        // Esperamos a que todos terminen. Sin join() el main reportaria
        // antes de que acabe la simulacion.
        try {
            generador.join();
            for (int i = 0; i < numCajeros; i++) {
                hilosCajeros[i].join();
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("Simulacion interrumpida");
            return;
        }

        long duracionTotalMs = System.currentTimeMillis() - inicio;
        imprimirReporte(cajeros, duracionTotalMs);
    }

    private static void imprimirReporte(Cajero[] cajeros, long duracionTotalMs) {
        System.out.println();
        System.out.println("===== REPORTE FINAL =====");
        System.out.println("Duracion total: " + duracionTotalMs + " ms");

        int totalAtendidos = 0;
        long esperaTotalMs = 0;

        for (int i = 0; i < cajeros.length; i++) {
            Cajero c = cajeros[i];
            double ocupacion = 100.0 * c.getTiempoOcupadoMs() / duracionTotalMs;
            System.out.printf("Cajero %d: %d clientes, ocupacion %.1f%%%n",
                    c.getNumero(), c.getClientesAtendidos(), ocupacion);

            totalAtendidos += c.getClientesAtendidos();
            esperaTotalMs += c.getEsperaAcumuladaClientesMs();
        }

        if (totalAtendidos > 0) {
            System.out.printf("Espera promedio: %.1f ms (%d clientes)%n",
                    (double) esperaTotalMs / totalAtendidos, totalAtendidos);
        }
    }
}
```

**Para experimentar:** sube `numCajeros` a 5 y luego bájalo a 1. Observa cómo cambian la espera promedio y la ocupación.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**Alternativa 1: cajeros que consultan la cola en bucle con `sleep` corto (polling).**
Es lo que primero se le ocurre a mucha gente: `while (cola.isEmpty()) { Thread.sleep(50); }`. Se descartó por dos razones. Cada cajero despierta continuamente aunque no haya trabajo, y aun con `sleep` introduce latencia artificial (un cliente puede esperar hasta 50 ms extra sin motivo). Además, el chequeo `isEmpty()` seguido de `poll()` fuera de un bloque sincronizado tiene una condición de carrera: dos cajeros ven un cliente y solo uno lo consigue. Con `wait()`/`notifyAll()` dentro del monitor, la comprobación y la extracción son atómicas.

**Alternativa 2: una cola por cajero (como las filas de un supermercado).**
Es más "realista" y más fácil de sincronizar, pero se descartó porque el rendimiento es peor. Un cliente con una atención larga bloquea a todos los que están detrás en su fila mientras otro cajero está libre. Con una cola única, el primer cajero libre toma al siguiente cliente, y por eso muchos bancos reales usan una sola fila serpenteante. Lo puedes comprobar con el reporte, comparando ocupación y espera promedio entre ambos modelos.

**Nota para después:** en producción usarías `BlockingQueue` de `java.util.concurrent`, que hace exactamente lo que escribimos a mano en `ColaClientes`. Aquí se evitó porque el objetivo es entender `wait()`/`notifyAll()` por dentro.

## 6. EXTENSIÓN SUGERIDA

**Clientes impacientes:** cada `Cliente` tiene una paciencia máxima (por ejemplo, entre 1 y 3 segundos) y si lleva más tiempo esperando que ella, **se va sin ser atendido**. El reporte debe mostrar también cuántos abandonaron.

Para pensar, sin implementarlo:

- ¿Quién descarta al cliente caducado: `ColaClientes.tomar()` o el `Cajero`? ¿Qué cambia en la cohesión de cada clase según tu elección?
- ¿Dónde contarías los abandonos de forma que el conteo sea correcto con varios cajeros descartando a la vez?
- ¿Qué pasa con `tomar()` si al descartar clientes la cola queda vacía mientras aún está abierta? ¿Hay que volver a esperar en `wait()`?
