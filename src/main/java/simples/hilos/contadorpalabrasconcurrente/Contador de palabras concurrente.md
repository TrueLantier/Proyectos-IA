Dejaste el campo de conceptos sin rellenar, así que asumí este foco: **hilos con `Runnable`, `join`, `synchronized` y uso básico de `HashMap`**. Como pediste, el texto de entrada vive en memoria (nada de archivos), y los generics aparecen solo como *uso* de `HashMap<String, Integer>`, sin definir clases genéricas propias.

---

## 1. DESCRIPCIÓN

El programa cuenta la frecuencia de palabras en un conjunto grande de documentos repartiendo el trabajo entre varios hilos. Cada hilo procesa su porción y al final se combinan los resultados en un contador común. Para validar, se compara con una versión secuencial y se mide el tiempo de ambas.

## 2. REQUISITOS FUNCIONALES

- Procesar un arreglo de documentos (`String[]`) repartido entre N hilos.
- Normalizar el texto: minúsculas, ignorar puntuación y números.
- Combinar los conteos parciales en un resultado global **sin perder ni duplicar cuentas**.
- Mostrar el total de palabras, las palabras distintas y el top 5 más frecuentes.
- Verificar que el resultado concurrente es idéntico al secuencial.

## 3. PISTA DE ARQUITECTURA (sin código)

Hay **5 piezas**, cada una con una sola responsabilidad:

1. Una que **fabrica los datos de prueba** (un corpus grande en memoria).
2. Una **utilidad sin estado** que convierte un texto en un arreglo de palabras limpias.
3. Una **tarea ejecutable por un hilo**: recibe un rango de documentos y cuenta lo suyo.
4. Un **contenedor del resultado final**, compartido por todos los hilos.
5. Una clase `Main` que **orquesta**: crea, lanza, espera y compara.

Antes de mirar el código, intenta responder:

- ¿Qué datos se comparten entre hilos y cuáles deberían ser privados de cada uno?
- Si dos hilos hacen `put` en el mismo `HashMap` a la vez, ¿qué puede pasar?
- ¿Cuántas veces por hilo crees que *hace falta* sincronizar? ¿Una por palabra o menos?
- ¿Cómo sabe `main` que todos terminaron antes de imprimir?

---

## 4. CÓDIGO COMPLETO

**Corpus.java**
```java
/** Genera datos de prueba en memoria. */
public class Corpus {

    private static final String[] BASE = {
        "El perro corre por el parque y el gato duerme en el sofa.",
        "Java es un lenguaje de programacion; Java es muy usado en backend.",
        "Los hilos permiten hacer varias tareas a la vez, pero hay que sincronizar.",
        "El gato y el perro son amigos, aunque el gato no lo admite.",
        "Programar con hilos es dificil: las condiciones de carrera aparecen sin avisar.",
        "En el parque hay un perro, un gato y un programador de Java."
    };

    /** Repite los textos base para tener suficiente trabajo que repartir. */
    public static String[] cargar(int repeticiones) {
        String[] resultado = new String[BASE.length * repeticiones];
        for (int i = 0; i < resultado.length; i++) {
            resultado[i] = BASE[i % BASE.length];
        }
        return resultado;
    }
}
```

**Normalizador.java**
```java
/** Utilidad sin estado: segura de llamar desde cualquier hilo. */
public class Normalizador {

    public static String[] dividir(String texto) {
        // \\p{L} = cualquier letra (incluye tildes y ñ). Todo lo demas pasa a espacio.
        String limpio = texto.toLowerCase().replaceAll("[^\\p{L}]+", " ").trim();
        if (limpio.length() == 0) {
            return new String[0]; // "".split(" ") devolveria [""] y contaria una palabra vacia
        }
        return limpio.split(" ");
    }
}
```

**ContadorGlobal.java**
```java
import java.util.Arrays;
import java.util.HashMap;

/**
 * Resultado compartido por todos los hilos.
 * HashMap NO es thread-safe, asi que TODO acceso pasa por metodos synchronized.
 */
public class ContadorGlobal {

    private final HashMap<String, Integer> total = new HashMap<String, Integer>();

    /** Suma un mapa parcial al global. Seccion critica corta: una vez por hilo. */
    public synchronized void fusionar(HashMap<String, Integer> parcial) {
        String[] claves = parcial.keySet().toArray(new String[0]);
        for (int i = 0; i < claves.length; i++) {
            String palabra = claves[i];
            int cantidadParcial = parcial.get(palabra);
            Integer actual = total.get(palabra);
            if (actual == null) {
                total.put(palabra, cantidadParcial);
            } else {
                total.put(palabra, actual + cantidadParcial);
            }
        }
    }

    public synchronized int cantidadDe(String palabra) {
        Integer c = total.get(palabra);
        if (c == null) {
            return 0;
        }
        return c;
    }

    public synchronized int palabrasDistintas() {
        return total.size();
    }

    public synchronized int totalPalabras() {
        String[] claves = total.keySet().toArray(new String[0]);
        int suma = 0;
        for (int i = 0; i < claves.length; i++) {
            suma += total.get(claves[i]);
        }
        return suma;
    }

    /** Devuelve las n palabras mas frecuentes (empates: orden alfabetico). */
    public synchronized String[] topN(int n) {
        String[] claves = total.keySet().toArray(new String[0]);
        Arrays.sort(claves); // orden alfabetico => desempate determinista
        boolean[] usada = new boolean[claves.length];
        int limite = Math.min(n, claves.length);
        String[] resultado = new String[limite];

        for (int k = 0; k < limite; k++) {
            int mejor = -1;
            for (int i = 0; i < claves.length; i++) {
                if (!usada[i] && (mejor == -1
                        || total.get(claves[i]) > total.get(claves[mejor]))) {
                    mejor = i;
                }
            }
            usada[mejor] = true;
            resultado[k] = claves[mejor];
        }
        return resultado;
    }

    /** Compara exactamente palabra por palabra con otro contador. */
    public synchronized boolean igualA(ContadorGlobal otro) {
        if (total.size() != otro.palabrasDistintas()) {
            return false;
        }
        String[] claves = total.keySet().toArray(new String[0]);
        for (int i = 0; i < claves.length; i++) {
            if (total.get(claves[i]) != otro.cantidadDe(claves[i])) {
                return false;
            }
        }
        return true;
    }
}
```

**ContadorWorker.java**
```java
import java.util.HashMap;

/** Tarea para un hilo: cuenta palabras de documentos[desde, hasta). */
public class ContadorWorker implements Runnable {

    private final String[] documentos;   // compartido, pero SOLO LECTURA: es seguro
    private final int desde;
    private final int hasta;
    private final ContadorGlobal global; // compartido y mutable: protegido por synchronized

    public ContadorWorker(String[] documentos, int desde, int hasta, ContadorGlobal global) {
        this.documentos = documentos;
        this.desde = desde;
        this.hasta = hasta;
        this.global = global;
    }

    @Override
    public void run() {
        // Mapa LOCAL: ningun otro hilo lo ve, asi que no necesita sincronizacion.
        HashMap<String, Integer> local = new HashMap<String, Integer>();

        for (int i = desde; i < hasta; i++) {
            String[] palabras = Normalizador.dividir(documentos[i]);
            for (int j = 0; j < palabras.length; j++) {
                String palabra = palabras[j];
                Integer actual = local.get(palabra);
                if (actual == null) {
                    local.put(palabra, 1);
                } else {
                    local.put(palabra, actual + 1);
                }
            }
        }

        // Unico punto de contacto con el estado compartido.
        global.fusionar(local);
    }
}
```

**Main.java**
```java
public class Main {

    public static void main(String[] args) {
        String[] documentos = Corpus.cargar(20000);
        int numHilos = 4;

        // --- Version secuencial (referencia) ---
        // OJO: llamamos run() directamente, NO start(): se ejecuta en el hilo main.
        ContadorGlobal secuencial = new ContadorGlobal();
        long inicio = System.nanoTime();
        new ContadorWorker(documentos, 0, documentos.length, secuencial).run();
        long msSecuencial = (System.nanoTime() - inicio) / 1000000;

        // --- Version concurrente ---
        ContadorGlobal concurrente = new ContadorGlobal();
        Thread[] hilos = new Thread[numHilos];
        int tamano = (documentos.length + numHilos - 1) / numHilos; // division con redondeo hacia arriba

        inicio = System.nanoTime();
        for (int h = 0; h < numHilos; h++) {
            int desde = h * tamano;
            int hasta = Math.min(desde + tamano, documentos.length);
            hilos[h] = new Thread(new ContadorWorker(documentos, desde, hasta, concurrente),
                                  "worker-" + h);
            hilos[h].start();
        }

        // join(): main espera a cada hilo. Ademas garantiza que main VE lo que escribieron.
        for (int h = 0; h < numHilos; h++) {
            try {
                hilos[h].join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                System.out.println("Interrumpido mientras esperaba a " + hilos[h].getName());
                return;
            }
        }
        long msConcurrente = (System.nanoTime() - inicio) / 1000000;

        // --- Resultados ---
        System.out.println("Total de palabras:   " + concurrente.totalPalabras());
        System.out.println("Palabras distintas:  " + concurrente.palabrasDistintas());
        String[] top = concurrente.topN(5);
        for (int i = 0; i < top.length; i++) {
            System.out.println((i + 1) + ". " + top[i] + " -> " + concurrente.cantidadDe(top[i]));
        }
        System.out.println("Secuencial: " + msSecuencial + " ms | Concurrente: " + msConcurrente + " ms");
        System.out.println("Resultados identicos: " + secuencial.igualA(concurrente));
    }
}
```

> Con textos tan cortos, el ahorro de tiempo puede ser modesto o incluso nulo (crear hilos y la primera ejecución de la JVM tienen coste). Cambia `20000` y `numHilos` y observa cuándo compensa.

---

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**Alternativa 1: un único mapa compartido, con cada hilo incrementando palabra por palabra dentro de `synchronized`.**
Es correcta y más corta, pero obliga a pelear por el mismo lock millones de veces. Los hilos pasan casi todo el tiempo esperándose y puedes acabar más lento que el secuencial. Con mapas locales y una sola fusión por hilo, la sección crítica se reduce a una vez por hilo.

**Alternativa 2: `ConcurrentHashMap` + `ExecutorService`.**
Es lo que usarías en producción, pero queda fuera por tus restricciones, y además esconde justo lo que aquí quieres aprender: qué es una sección crítica, qué garantiza `join` y por qué un `HashMap` normal no es seguro.

**Sobre `volatile`:** no hace falta porque no hay banderas compartidas. `join()` ya establece la relación *happens-before*: lo que escribió un hilo es visible para quien lo esperó.

---

## 6. EXTENSIÓN SUGERIDA (solo para pensar)

**Reparto dinámico de trabajo.** Hoy cada hilo recibe un rango fijo. Imagina que los documentos tienen tamaños muy desiguales: un hilo termina pronto y otro sigue trabajando solo. ¿Cómo lo arreglarías haciendo que cada hilo *pida* el siguiente documento cuando esté libre?

Preguntas guía:

- ¿Qué dato nuevo y compartido necesitarías? ¿Quién lo protege?
- ¿Cuántos hilos podrían leer ese dato a la vez sin que haya conflicto?
- ¿Qué cambiaría en `ContadorWorker` y qué quedaría igual?
- ¿Seguiría siendo necesario el mapa local por hilo?

Cuando tengas tu hipótesis de la arquitectura de la sección 3 (aunque sea a medias), cuéntamela y la comparamos con esta solución.
