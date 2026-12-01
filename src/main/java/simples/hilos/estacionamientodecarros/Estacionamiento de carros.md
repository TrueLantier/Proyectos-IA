# Mini proyecto: Estacionamiento con plazas limitadas

El enunciado dejaba el foco entre corchetes, así que lo deduje de tus restricciones: **hilos (Thread/Runnable) + sincronización con `synchronized`/`wait`/`notifyAll` + colecciones (`Queue`, `Map`)**. No hay persistencia en archivos ni clases genéricas propias. Solo uso `Queue<Integer>` y `Map<Integer, String>`, que ya sabes usar. Todos los bucles son `for` clásicos.

## 1. DESCRIPCIÓN

Un estacionamiento tiene N plazas numeradas. Varios coches, cada uno en su propio hilo, llegan en momentos aleatorios, esperan un tiempo máximo por una plaza libre, se estacionan un rato y se van. Si la espera se agota, el coche se marcha frustrado. Un hilo monitor imprime el estado cada 500 ms.

## 2. REQUISITOS FUNCIONALES

- El estacionamiento tiene capacidad fija (p. ej. 3) y nunca puede haber más coches que plazas.
- Cada plaza tiene número, y se sabe qué matrícula la ocupa.
- Un coche sin plaza libre espera, pero con tiempo máximo (timeout).
- Al salir un coche, la plaza queda disponible para quien espere.
- Un monitor muestra periódicamente el estado.
- Al terminar se muestra un resumen: atendidos vs. rechazados.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de seguir)

Tapa lo que sigue y respóndete esto:

1. ¿Cuál es el **recurso compartido** y qué clase debería ser su dueña? ¿Dónde vive el *lock*?
2. ¿Qué estructuras necesitas para saber **qué plazas están libres** y **quién ocupa cada una**? Piensa en `Queue` vs `List` vs `Map`: ¿qué operación haces más (sacar la primera libre, devolver una, buscar por número)?
3. ¿Qué es un coche: un *dato* o una *tarea*? ¿Y el monitor?
4. ¿Quién decide que el programa termina, si el monitor tiene un bucle infinito y no puedes usar `volatile` como bandera?

Estructura esperada: **4 clases**. Una es el monitor compartido con todo el estado, otra es la tarea de cada coche, otra el hilo observador, y el `Main` que orquesta.

## 4. CÓDIGO COMPLETO

**Parking.java**
```java
import java.util.LinkedList;
import java.util.Map;
import java.util.Queue;
import java.util.TreeMap;

/**
 * Recurso compartido. TODO el estado mutable vive aqui y SOLO se toca
 * dentro de metodos synchronized, asi que hay un unico lock (this)
 * protegiendo todos los invariantes.
 */
public class Parking {

    private final int capacidad;

    // Plazas libres en orden FIFO: poll() saca la primera, offer() devuelve una.
    private final Queue<Integer> plazasLibres = new LinkedList<Integer>();

    // plaza -> matricula. TreeMap para que el toString salga ordenado por plaza.
    private final Map<Integer, String> ocupadas = new TreeMap<Integer, String>();

    private int atendidos = 0;
    private int rechazados = 0;

    public Parking(int capacidad) {
        this.capacidad = capacidad;
        for (int i = 1; i <= capacidad; i++) {
            plazasLibres.offer(i);
        }
    }

    /**
     * Intenta entrar. Espera como maximo maxEsperaMs.
     * Devuelve el numero de plaza, o -1 si se agoto la espera.
     */
    public synchronized int entrar(String matricula, long maxEsperaMs)
            throws InterruptedException {

        long limite = System.currentTimeMillis() + maxEsperaMs;

        // SIEMPRE while, nunca if: al despertar hay que re-comprobar la condicion
        // (otro coche pudo quedarse la plaza antes que nosotros, o fue un timeout).
        while (plazasLibres.isEmpty()) {
            long restante = limite - System.currentTimeMillis();
            if (restante <= 0) {
                return -1; // timeout
            }
            wait(restante); // suelta el lock mientras espera
        }

        int plaza = plazasLibres.poll();
        ocupadas.put(plaza, matricula);
        atendidos++;
        return plaza;
    }

    public synchronized void salir(int plaza) {
        String matricula = ocupadas.remove(plaza);
        if (matricula == null) {
            throw new IllegalStateException("La plaza " + plaza + " no estaba ocupada");
        }
        plazasLibres.offer(plaza);
        // notifyAll y no notify: los que esperan tienen timeouts distintos y
        // no controlamos cual despierta; que compitan y re-comprueben el while.
        notifyAll();
    }

    public synchronized void registrarRechazo() {
        rechazados++;
    }

    // Devuelve un String (inmutable) en vez de exponer las colecciones:
    // si devolviera 'ocupadas', el monitor la leeria SIN lock.
    public synchronized String estado() {
        return "Ocupadas " + ocupadas + " | Libres " + plazasLibres
                + " (" + ocupadas.size() + "/" + capacidad + ")";
    }

    public synchronized String resumen() {
        return "Atendidos: " + atendidos + " | Rechazados: " + rechazados;
    }
}
```

**Coche.java**
```java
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
```

**Monitor.java**
```java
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
```

**Main.java**
```java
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
```

Compilar y ejecutar: `javac *.java && java Main`. La salida cambia en cada ejecución, y eso es normal: es no determinismo real de hilos.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `Semaphore` en vez de `wait/notifyAll`.** En código real, `Semaphore.tryAcquire(timeout)` sería probablemente mi elección: menos código y menos errores. Lo descarté porque aquí el objetivo es entender el patrón monitor (condición + `while` + `wait` + `notifyAll`), que es la base sobre la que se construye todo lo demás. Además, el semáforo cuenta permisos pero no sabe *qué* plaza te toca, así que necesitarías sincronizar aparte la asignación de números.

**b) `ConcurrentHashMap` o `Collections.synchronizedMap` en vez de un lock único.** Parece más moderno, pero el invariante abarca **dos estructuras a la vez** (sacar de `plazasLibres` y meter en `ocupadas` debe ser atómico). Colecciones individualmente thread-safe no hacen atómica esa operación compuesta, y tendrías una ventana donde el estado es inconsistente.

**Nota honesta sobre `Monitor extends Thread`.** En general, `Runnable` es preferible: separa la tarea de su ejecución y no gasta tu única herencia. Dejé `Monitor` como `Thread` solo para que contrastes ambas formas. Aquí funcionaría igual con `Runnable`.

## 6. EXTENSIÓN SUGERIDA

**Turno justo (FIFO).** Con `notifyAll`, cuando se libera una plaza *cualquier* coche en espera puede quedársela, incluso uno que llegó después que otro. Piensa, sin implementarlo todavía:

- ¿Dónde vivirían los coches que esperan, y qué estructura garantiza el orden de llegada?
- ¿Cómo sabría un coche concreto que ya le toca, si todos despiertan con el mismo `notifyAll`?
- ¿Qué pasa con el coche que abandona por timeout estando en mitad de la cola?

Esa última pregunta es la difícil, y es donde se ve por qué el `Semaphore` con `fair = true` existe.
