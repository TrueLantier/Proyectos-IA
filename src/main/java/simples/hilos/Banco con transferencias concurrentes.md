# Proyecto: Banco con transferencias concurrentes

## 1. DESCRIPCIÓN

Un banco en memoria con varias cuentas, sobre el que varios hilos hacen transferencias aleatorias entre cuentas al mismo tiempo. Al final se comprueba que el dinero total no cambió, es decir, que no se perdió ni se creó dinero por condiciones de carrera, y que el programa termina sin interbloqueo (deadlock).

**Conceptos que practica:** `Runnable`/`Thread`, `synchronized`, atomicidad de operaciones compuestas, orden de adquisición de locks, `join()` y visibilidad entre hilos.

## 2. REQUISITOS FUNCIONALES

- Crear un banco con N cuentas, todas con el mismo saldo inicial.
- Transferir un monto de una cuenta a otra. Si el origen no tiene fondos, la transferencia se rechaza sin modificar nada.
- Rechazar montos no positivos, cuentas inexistentes y transferencias de una cuenta a sí misma.
- Lanzar varios hilos, cada uno con un número fijo de transferencias aleatorias.
- Al terminar, mostrar transferencias exitosas y rechazadas, y verificar que el saldo total es igual al inicial.

## 3. PISTA DE ARQUITECTURA (sin código)

Intenta responder esto antes de seguir leyendo:

- Hay 4 clases. Una representa el dinero de una persona, otra agrupa las cuentas y ofrece la operación de transferir, otra es la tarea que ejecuta cada hilo y otra es el punto de entrada. ¿Cuál es cuál?
- La transferencia son dos pasos: restar en el origen y sumar en el destino. ¿Qué pasa si otro hilo mira los saldos entre esos dos pasos? ¿Qué objeto(s) hay que bloquear para evitarlo?
- Si bloqueas "primero el origen, luego el destino", imagina al hilo 1 haciendo A→B y al hilo 2 haciendo B→A a la vez. ¿Qué ocurre? ¿Qué regla simple y determinista podrías imponer sobre el orden de los locks para que eso sea imposible?
- No puedes usar `volatile` ni `ExecutorService`. ¿Cómo sabe el `main` que los hilos terminaron y que ve sus resultados finales?

*(Haz tu boceto de clases aquí abajo antes de bajar a la solución.)*

---

## 4. CÓDIGO COMPLETO

Cuatro archivos en el mismo paquete (o sin paquete). Los montos van en **centavos como `long`** para evitar errores de redondeo de `double`.

### `CuentaBancaria.java`

```java
/**
 * Una cuenta con id fijo y saldo mutable.
 * Los metodos que tocan el saldo son synchronized: asi cada cuenta es
 * segura por si sola Y se garantiza la visibilidad de los cambios entre hilos
 * (sin volatile, la lectura/escritura bajo el mismo monitor ya lo asegura).
 */
public class CuentaBancaria {

    private final int id;       // final: nunca cambia, se puede leer sin lock
    private long saldo;         // en centavos; SOLO se accede dentro de synchronized

    public CuentaBancaria(int id, long saldoInicial) {
        this.id = id;
        this.saldo = saldoInicial;
    }

    public int getId() {
        return id;
    }

    public synchronized long getSaldo() {
        return saldo;
    }

    /** Resta si hay fondos suficientes. Devuelve true si pudo. */
    public synchronized boolean retirar(long monto) {
        if (saldo < monto) {
            return false;
        }
        saldo -= monto;
        return true;
    }

    public synchronized void depositar(long monto) {
        saldo += monto;
    }
}
```

### `Banco.java`

```java
/**
 * Agrupa las cuentas y ofrece la operacion de transferencia.
 * Se usa un array simple porque el numero de cuentas es fijo.
 */
public class Banco {

    private final CuentaBancaria[] cuentas;

    public Banco(int numeroCuentas, long saldoInicialPorCuenta) {
        cuentas = new CuentaBancaria[numeroCuentas];
        for (int i = 0; i < cuentas.length; i++) {
            cuentas[i] = new CuentaBancaria(i, saldoInicialPorCuenta);
        }
    }

    public int getNumeroCuentas() {
        return cuentas.length;
    }

    /**
     * Transfiere 'monto' centavos de una cuenta a otra, de forma atomica.
     *
     * @return true si se realizo; false si el origen no tenia fondos.
     * @throws IllegalArgumentException si los parametros son invalidos.
     */
    public boolean transferir(int idOrigen, int idDestino, long monto) {
        if (monto <= 0) {
            throw new IllegalArgumentException("El monto debe ser positivo");
        }
        if (idOrigen == idDestino) {
            throw new IllegalArgumentException("Origen y destino son la misma cuenta");
        }
        if (idOrigen < 0 || idOrigen >= cuentas.length
                || idDestino < 0 || idDestino >= cuentas.length) {
            throw new IllegalArgumentException("Cuenta inexistente");
        }

        CuentaBancaria origen = cuentas[idOrigen];
        CuentaBancaria destino = cuentas[idDestino];

        // CLAVE ANTI-DEADLOCK: siempre bloqueamos primero la cuenta de menor id,
        // sin importar cual sea origen o destino. Asi, dos hilos que hacen
        // A->B y B->A piden los locks en el MISMO orden y nunca se esperan en circulo.
        CuentaBancaria primera;
        CuentaBancaria segunda;
        if (origen.getId() < destino.getId()) {
            primera = origen;
            segunda = destino;
        } else {
            primera = destino;
            segunda = origen;
        }

        // Mantenemos AMBOS locks durante toda la operacion: ningun otro hilo
        // puede ver (ni modificar) estas cuentas en un estado intermedio.
        // Los metodos de CuentaBancaria tambien son synchronized, pero como el
        // monitor es reentrante, el mismo hilo los vuelve a adquirir sin problema.
        synchronized (primera) {
            synchronized (segunda) {
                if (!origen.retirar(monto)) {
                    return false;   // sin fondos: no se modifico nada
                }
                destino.depositar(monto);
                return true;
            }
        }
    }

    /**
     * Suma de todos los saldos. Solo es fiable si no hay transferencias en curso
     * (por ejemplo, despues de hacer join() a todos los hilos).
     */
    public long saldoTotal() {
        long total = 0;
        for (int i = 0; i < cuentas.length; i++) {
            total += cuentas[i].getSaldo();
        }
        return total;
    }
}
```

### `TransferenciaWorker.java`

```java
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
```

### `Main.java`

```java
public class Main {

    private static final int NUM_CUENTAS = 5;
    private static final long SALDO_INICIAL = 100000;   // 1000.00
    private static final int NUM_HILOS = 8;
    private static final int TRANSFERENCIAS_POR_HILO = 20000;

    public static void main(String[] args) throws InterruptedException {
        Banco banco = new Banco(NUM_CUENTAS, SALDO_INICIAL);
        long totalAntes = banco.saldoTotal();

        TransferenciaWorker[] workers = new TransferenciaWorker[NUM_HILOS];
        Thread[] hilos = new Thread[NUM_HILOS];

        // Primero creamos todos, luego arrancamos: asi empiezan casi a la vez.
        for (int i = 0; i < NUM_HILOS; i++) {
            workers[i] = new TransferenciaWorker(banco, TRANSFERENCIAS_POR_HILO);
            hilos[i] = new Thread(workers[i], "worker-" + i);
        }
        for (int i = 0; i < NUM_HILOS; i++) {
            hilos[i].start();
        }

        // Esperamos a que todos terminen. Si hubiera deadlock, el programa
        // se quedaria colgado justo aqui.
        for (int i = 0; i < NUM_HILOS; i++) {
            hilos[i].join();
        }

        int exitosas = 0;
        int rechazadas = 0;
        for (int i = 0; i < NUM_HILOS; i++) {
            exitosas += workers[i].getExitosas();
            rechazadas += workers[i].getRechazadas();
        }

        long totalDespues = banco.saldoTotal();

        System.out.println("Transferencias exitosas:  " + exitosas);
        System.out.println("Transferencias rechazadas: " + rechazadas);
        System.out.println("Total antes:   " + formatear(totalAntes));
        System.out.println("Total despues: " + formatear(totalDespues));
        System.out.println(totalAntes == totalDespues
                ? "OK: el dinero total se conserva."
                : "ERROR: se perdio o creo dinero (condicion de carrera).");
    }

    private static String formatear(long centavos) {
        return (centavos / 100) + "." + String.format("%02d", centavos % 100);
    }
}
```

**Experimento recomendado:** quita los `synchronized` de `CuentaBancaria` y del bloque de `transferir`, y ejecuta varias veces. Lo normal es que aparezca el mensaje de ERROR. Es la mejor forma de ver que la carrera de datos existe de verdad.

---

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**Alternativa 1: bloquear siempre en el orden "origen, luego destino".**
Es lo primero que se le ocurre a cualquiera, y es incorrecto: con A→B en un hilo y B→A en otro, cada uno retiene un lock y espera el del otro, y tienes un deadlock. Lo peor es que puede funcionar bien miles de veces y colgarse la siguiente, así que un test que pasa no demuestra que no haya deadlock. La garantía aquí viene del diseño (orden total por id), no de las pruebas.

**Alternativa 2: un único lock global (`synchronized` en `Banco.transferir`, o un solo objeto candado).**
Es correcta y trivial de razonar, y no puede dar deadlock. Pero serializa todas las transferencias, incluso las de cuentas disjuntas (0→1 y 2→3 podrían ir en paralelo). Con 8 hilos haciendo trabajo mínimo no se nota, pero en un sistema real el lock global se convierte en cuello de botella. El orden de locks por cuenta da concurrencia real a cambio de un poco más de cuidado.

Una nota sobre el saldo en `long`: con `double`, sumar y restar montos decimales acumula errores de representación y tu verificación "total antes == total después" fallaría por motivos que nada tienen que ver con la concurrencia.

## 6. EXTENSIÓN SUGERIDA

**Hilo auditor.** Un hilo extra que, mientras las transferencias siguen en marcha, calcula periódicamente el saldo total y comprueba que sea siempre igual al inicial.

Para pensar, sin implementarlo todavía:

- Si `saldoTotal()` recorre las cuentas leyendo una por una (como ahora), ¿puede ver un total incorrecto aunque cada transferencia sea atómica? ¿En qué instante exacto?
- Para obtener una "foto" consistente, ¿qué locks tendría que tomar el auditor y en qué orden?
- ¿Qué coste tendría eso para el resto de hilos mientras el auditor trabaja?
