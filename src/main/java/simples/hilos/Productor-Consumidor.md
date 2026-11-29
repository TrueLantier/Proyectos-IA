# Mini proyecto: Productor-Consumidor con buffer acotado

Foco: hilos, `synchronized`, `wait()`/`notifyAll()` y coordinación de arranque y parada. Evité generics y persistencia a propósito: el buffer es un arreglo circular de `String`.

## 1. DESCRIPCIÓN

Simulas una línea de procesamiento de pedidos. Varios hilos productores generan pedidos y los dejan en un buffer de capacidad fija. Varios hilos consumidores los sacan y los "procesan". Si el buffer está lleno, los productores esperan, y si está vacío, esperan los consumidores. Al final, el programa verifica que todo lo producido fue consumido.

## 2. REQUISITOS FUNCIONALES

- El buffer tiene capacidad fija (configurable) y es seguro entre hilos.
- `poner()` bloquea si el buffer está lleno; `tomar()` bloquea si está vacío.
- N productores generan cada uno M pedidos con un nombre único (`P1-pedido3`).
- K consumidores procesan pedidos con un retardo simulado.
- Los consumidores terminan limpiamente cuando ya no habrá más trabajo (sin hilos colgados).
- Al final, el `main` imprime total producido vs. total consumido.
- Ningún pedido se pierde ni se procesa dos veces.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de bajar)

Piensa en estas preguntas antes de mirar el código:

1. ¿Cuántas clases necesitas como mínimo? Yo pienso en **cuatro**: una para el recurso compartido, una por cada rol, y un punto de entrada.
2. ¿Dónde debe vivir la lógica de "esperar si está lleno"? ¿En los productores o en el recurso compartido? ¿Qué pasaría con el encapsulamiento en cada caso?
3. Un arreglo de tamaño fijo se usa como cola. ¿Qué pasa cuando llegas al final del arreglo? ¿Qué operación matemática evita desplazar elementos?
4. Para `wait()`, ¿`if` o `while`? ¿Qué le puede pasar a un hilo que despierta y ya no se cumple la condición?
5. Sin `volatile` y sin banderas compartidas, ¿cómo le dices a un consumidor bloqueado en `wait()` que ya no vendrá más trabajo? Pista: el propio dato puede llevar el mensaje.
6. ¿Cómo lee el `main` los contadores de cada hilo sin que sean variables compartidas con locks? Piensa en lo que garantiza `join()`.

Estructura que yo usé:

```
BufferAcotado   -> recurso compartido (monitor): poner() / tomar()
Productor       -> implements Runnable
Consumidor      -> extends Thread
Main            -> crea hilos, arranca, espera, verifica
```

## 4. CÓDIGO COMPLETO

### BufferAcotado.java

```java
/**
 * Buffer circular de capacidad fija. Es el "monitor": todo el estado
 * compartido vive aqui y solo se toca dentro de metodos synchronized.
 */
public class BufferAcotado {

    // Mensaje especial ("poison pill") que indica "no hay mas trabajo".
    public static final String FIN = "__FIN__";

    private final String[] datos;
    private int cabeza = 0;   // indice del proximo elemento a LEER
    private int cola = 0;     // indice de la proxima posicion a ESCRIBIR
    private int cantidad = 0; // elementos actualmente en el buffer

    public BufferAcotado(int capacidad) {
        if (capacidad <= 0) {
            throw new IllegalArgumentException("La capacidad debe ser > 0");
        }
        this.datos = new String[capacidad];
    }

    public synchronized void poner(String item) throws InterruptedException {
        // while, NO if: al despertar hay que re-verificar la condicion.
        // Otro hilo pudo llenar el buffer antes de que nosotros obtengamos el lock.
        while (cantidad == datos.length) {
            wait(); // libera el lock y duerme hasta que alguien llame notify
        }
        datos[cola] = item;
        cola = (cola + 1) % datos.length; // circular: vuelve a 0 al llegar al final
        cantidad++;
        notifyAll(); // despierta a todos; los consumidores dormidos podran avanzar
    }

    public synchronized String tomar() throws InterruptedException {
        while (cantidad == 0) {
            wait();
        }
        String item = datos[cabeza];
        datos[cabeza] = null; // ayuda al GC y facilita depurar
        cabeza = (cabeza + 1) % datos.length;
        cantidad--;
        notifyAll(); // despierta a los productores dormidos
        return item;
    }

    public synchronized int getCantidad() {
        return cantidad;
    }
}
```

### Productor.java

```java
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
        try {
            for (int i = 1; i <= totalItems; i++) {
                String pedido = nombre + "-pedido" + i;
                buffer.poner(pedido); // puede bloquearse si esta lleno
                producidos++;
                System.out.println("[+] " + nombre + " produjo " + pedido);
                Thread.sleep(azar.nextInt(100)); // simula tiempo de generacion
            }
        } catch (InterruptedException e) {
            // Buena practica: restaurar el flag de interrupcion y salir.
            Thread.currentThread().interrupt();
            System.out.println("[!] " + nombre + " interrumpido");
        }
    }

    public int getProducidos() {
        return producidos;
    }
}
```

### Consumidor.java

```java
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
        try {
            while (true) {
                String pedido = buffer.tomar(); // puede bloquearse si esta vacio
                if (pedido.equals(BufferAcotado.FIN)) {
                    break; // me avisaron que no hay mas trabajo
                }
                consumidos++;
                System.out.println("    [-] " + getName() + " proceso " + pedido);
                Thread.sleep(azar.nextInt(200)); // simula procesamiento (mas lento)
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.out.println("[!] " + getName() + " interrumpido");
        }
        System.out.println("    [x] " + getName() + " termina. Total: " + consumidos);
    }

    public int getConsumidos() {
        return consumidos;
    }
}
```

### Main.java

```java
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
            hilosProductores[i] = new Thread(productores[i]);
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
```

**Experimentos para hacer tú:** cambia `while` por `if` en `poner`/`tomar` y sube hilos y capacidad a 1 para ver cómo se rompe. Cambia `notifyAll()` por `notify()` y observa si el programa se cuelga alguna vez. Haz los productores más rápidos que los consumidores y viceversa, e imprime `buffer.getCantidad()` para ver cómo se comporta el buffer en cada caso.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `ArrayBlockingQueue` / `BlockingQueue` en lugar de un buffer propio.** En un proyecto real es la opción correcta: está probada, es más rápida y expresa la intención. Aquí se descartó porque el objetivo es entender el mecanismo (monitor, condición, `wait`/`notifyAll`) que esas clases esconden. Si no lo has implementado una vez a mano, las clases de `java.util.concurrent` se vuelven cajas negras.

**b) Bandera de parada (`boolean terminado`) en lugar de poison pill.** Sin `volatile` no hay garantía de visibilidad entre hilos. Además, aunque la bandera fuera visible, un consumidor dormido en `wait()` no la revisa hasta que alguien lo despierte. El mensaje `FIN` viaja por el mismo canal sincronizado que los datos, así que resuelve visibilidad y despertar a la vez. El coste: el `main` debe conocer cuántos consumidores hay, y un `FIN` mal contado deja hilos colgados. El mismo razonamiento descarta el busy-waiting con `sleep()`: desperdicia CPU y añade latencia.

## 6. EXTENSIÓN SUGERIDA (para pensar, sin implementar)

**Timeout en `poner()`**: que un productor no espere indefinidamente, sino hasta X milisegundos, y devuelva `false` si el buffer sigue lleno (el pedido se "rechaza" y se cuenta aparte).

Preguntas para diseñarlo:
- `wait()` acepta un tiempo máximo. Al despertar, ¿cómo distingues si fue por `notifyAll()` o por expiración del plazo?
- Si un hilo se despierta por una notificación pero otro ya llenó el buffer, vuelve a esperar. ¿Cómo evitas que reinicie el plazo completo cada vez? Piensa en calcular un instante límite con `System.currentTimeMillis()`.
- ¿Cambia la firma de `poner()`? ¿Qué cambia en `Productor` y en el resumen final del `main`, que ahora debería reportar tres números (producido, rechazado, consumido) y cuadrarlos?

Cuando tengas tu propuesta de estructura (sección 3), cuéntame cuánto se parece a la mía.
