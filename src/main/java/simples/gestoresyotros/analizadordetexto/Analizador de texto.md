# Mini proyecto: Analizador de texto extendido

**Conceptos a practicar:** `HashMap<String, Integer>` como contador de frecuencias, `TreeMap` (mapa ordenado por clave), `HashSet`, `Comparable` con doble criterio de orden, manipulación de `String` con regex básica y `StringBuilder`. Sin archivos, sin lambdas ni streams.

---

## 1. DESCRIPCIÓN

Aplicación de consola donde pegas un texto y obtienes estadísticas: total de palabras, palabras únicas, frases, longitud media, palabra más larga, ranking de las N palabras más frecuentes (con opción de ignorar palabras vacías como "el", "de", "que") y distribución de palabras por longitud. También permite consultar cuántas veces aparece una palabra concreta.

## 2. REQUISITOS FUNCIONALES

- Cargar un texto multilínea por consola (termina con una línea que contenga solo `FIN`).
- Resumen: palabras totales, únicas, frases, caracteres, longitud media, palabra más larga y diversidad léxica (únicas / totales).
- Top N palabras más frecuentes, con opción de excluir stop words. Empates: orden alfabético.
- Consultar las apariciones de una palabra concreta (sin distinguir mayúsculas).
- Distribución de palabras por longitud, ordenada de menor a mayor longitud.
- Las tildes y la ñ cuentan como letras. La puntuación nunca forma parte de una palabra.
- Un texto vacío o una opción inválida no deben romper el programa.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de seguir)

Son **4 clases**. Antes de bajar, intenta responder:

1. Para el ranking necesitas ordenar pares (palabra, conteo) por conteo descendente y, en empate, alfabéticamente. Un `Map` no se puede ordenar por valor. ¿Qué tipo de objeto pequeño crearías para poder usar `Collections.sort` igual que en el proyecto anterior?
2. ¿Quién calcula las estadísticas? ¿Debería recibir el texto crudo o ya "limpio"? ¿Dónde pondrías la lista de stop words y qué estructura te da búsqueda más rápida: `List` o `Set`?
3. ¿Qué estructura usarías para la distribución por longitud (longitud → cantidad) si quieres recorrerla ya ordenada sin ordenar nada tú? Piensa en la diferencia entre `HashMap` y `TreeMap`.
4. Si `"Hola,"`, `"hola"` y `"HOLA"` deben contar como la misma palabra, ¿en qué momento exacto del proceso normalizas, y qué pasaría con los conteos si lo hicieras después de contar?
5. ¿Cuál de las clases debería conocer `Scanner` y `System.out`? ¿Y cuáles no deberían saber que existe una consola?

## 4. CÓDIGO COMPLETO

### `WordCount.java`

```java
/**
 * Par (palabra, apariciones). Existe para poder ORDENAR: un Map no se
 * ordena por valor, pero una List<WordCount> si, gracias a Comparable.
 */
public class WordCount implements Comparable<WordCount> {

    private final String word;
    private final int count;

    public WordCount(String word, int count) {
        this.word = word;
        this.count = count;
    }

    public String getWord() { return word; }
    public int getCount() { return count; }

    /**
     * Orden natural: MAS frecuentes primero; si empatan, alfabetico.
     * Comparamos al reves (other vs this) para obtener orden descendente.
     */
    @Override
    public int compareTo(WordCount other) {
        if (this.count != other.count) {
            return Integer.compare(other.count, this.count);
        }
        return this.word.compareTo(other.word);
    }

    @Override
    public String toString() {
        return word + " (" + count + ")";
    }
}
```

### `TextAnalyzer.java`

```java
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Logica de analisis. Recibe un texto, lo procesa UNA vez en el constructor
 * y expone consultas. No imprime ni lee del teclado.
 */
public class TextAnalyzer {

    // Set: contains() es O(1) en promedio, en una List seria O(n).
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "el", "la", "los", "las", "un", "una", "unos", "unas",
            "de", "del", "a", "al", "en", "y", "o", "que", "se",
            "por", "con", "para", "es", "su", "lo", "como", "mas", "pero"));

    private final String text;
    private final List<String> words = new ArrayList<>();           // en orden de aparicion
    private final Map<String, Integer> frequencies = new HashMap<>(); // palabra -> conteo
    private final int sentenceCount;

    public TextAnalyzer(String text) {
        if (text == null || text.trim().isEmpty()) {
            throw new IllegalArgumentException("El texto esta vacio.");
        }
        this.text = text;
        tokenize();
        if (words.isEmpty()) {
            throw new IllegalArgumentException("El texto no contiene palabras.");
        }
        this.sentenceCount = countSentences();
    }

    /**
     * Normaliza ANTES de contar: minusculas + separar por cualquier cosa
     * que NO sea una letra. \p{L} = cualquier letra Unicode (incluye tildes y ñ).
     */
    private void tokenize() {
        String[] parts = text.toLowerCase().split("[^\\p{L}]+");
        for (String part : parts) {
            if (part.isEmpty()) {
                continue; // split puede dejar un "" al inicio
            }
            words.add(part);
            // Patron clasico de contador: valor actual (o 0) + 1
            Integer current = frequencies.get(part);
            if (current == null) {
                frequencies.put(part, 1);
            } else {
                frequencies.put(part, current + 1);
            }
        }
    }

    /** Frase = trozo no vacio entre terminadores . ! ? (aproximacion simple). */
    private int countSentences() {
        int count = 0;
        for (String piece : text.split("[.!?]+")) {
            if (!piece.trim().isEmpty()) {
                count++;
            }
        }
        return count;
    }

    public int getTotalWords() {
        return words.size();
    }

    public int getUniqueWords() {
        return frequencies.size();
    }

    public int getSentenceCount() {
        return sentenceCount;
    }

    public int getCharCount() {
        return text.length();
    }

    /** Diversidad lexica: 1.0 = nunca repites una palabra. */
    public double getLexicalDiversity() {
        return (double) getUniqueWords() / getTotalWords();
    }

    public double getAverageWordLength() {
        int totalLetters = 0;
        for (String w : words) {
            totalLetters += w.length();
        }
        return (double) totalLetters / words.size();
    }

    /** Si hay empate, gana la que aparece primero en el texto (> estricto). */
    public String getLongestWord() {
        String longest = words.get(0);
        for (String w : words) {
            if (w.length() > longest.length()) {
                longest = w;
            }
        }
        return longest;
    }

    /** Apariciones de una palabra; 0 si no esta. */
    public int getCount(String word) {
        Integer count = frequencies.get(word.trim().toLowerCase());
        return count == null ? 0 : count;
    }

    /** Top N por frecuencia. Convierte el mapa en lista de WordCount y ordena. */
    public List<WordCount> getTopWords(int n, boolean ignoreStopWords) {
        List<WordCount> ranking = new ArrayList<>();
        for (Map.Entry<String, Integer> entry : frequencies.entrySet()) {
            if (ignoreStopWords && STOP_WORDS.contains(entry.getKey())) {
                continue;
            }
            ranking.add(new WordCount(entry.getKey(), entry.getValue()));
        }
        Collections.sort(ranking); // usa WordCount.compareTo
        int limit = Math.min(n, ranking.size());
        // copia: subList es una "vista" y no queremos exponerla
        return new ArrayList<>(ranking.subList(0, limit));
    }

    /**
     * Longitud -> cantidad de palabras (con repeticiones).
     * TreeMap mantiene las claves ordenadas automaticamente.
     */
    public Map<Integer, Integer> getLengthDistribution() {
        Map<Integer, Integer> distribution = new TreeMap<>();
        for (String w : words) {
            Integer current = distribution.get(w.length());
            distribution.put(w.length(), current == null ? 1 : current + 1);
        }
        return distribution;
    }
}
```

### `Main.java`

```java
import java.util.List;
import java.util.Map;
import java.util.Scanner;

/** Capa de presentacion: menu, lectura de teclado y formato de salida. */
public class Main {

    private static final Scanner in = new Scanner(System.in);
    private static TextAnalyzer analyzer = null; // null = aun no hay texto cargado

    public static void main(String[] args) {
        boolean running = true;
        while (running) {
            printMenu();
            String option = in.nextLine().trim();
            try {
                switch (option) {
                    case "1": loadText();           break;
                    case "2": showSummary();        break;
                    case "3": showTopWords();       break;
                    case "4": searchWord();         break;
                    case "5": showDistribution();   break;
                    case "0": running = false;      break;
                    default:  System.out.println("Opcion no valida.");
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
        System.out.println("Hasta luego.");
    }

    private static void printMenu() {
        System.out.println("\n=== ANALIZADOR DE TEXTO ===");
        System.out.println("1. Cargar texto nuevo");
        System.out.println("2. Resumen");
        System.out.println("3. Top N palabras");
        System.out.println("4. Buscar una palabra");
        System.out.println("5. Distribucion por longitud");
        System.out.println("0. Salir");
        System.out.print("Opcion: ");
    }

    private static void loadText() {
        System.out.println("Pega tu texto. Termina con una linea que solo diga FIN:");
        StringBuilder sb = new StringBuilder(); // evita crear un String nuevo por linea
        while (true) {
            String line = in.nextLine();
            if (line.trim().equalsIgnoreCase("FIN")) {
                break;
            }
            sb.append(line).append("\n");
        }
        // Si lanza excepcion, 'analyzer' conserva el texto anterior.
        analyzer = new TextAnalyzer(sb.toString());
        System.out.println("Texto cargado: " + analyzer.getTotalWords() + " palabras.");
    }

    private static void showSummary() {
        requireText();
        System.out.println("Palabras totales : " + analyzer.getTotalWords());
        System.out.println("Palabras unicas  : " + analyzer.getUniqueWords());
        System.out.println("Frases           : " + analyzer.getSentenceCount());
        System.out.println("Caracteres       : " + analyzer.getCharCount());
        System.out.printf("Longitud media   : %.2f%n", analyzer.getAverageWordLength());
        System.out.println("Palabra mas larga: " + analyzer.getLongestWord());
        System.out.printf("Diversidad lexica: %.2f%n", analyzer.getLexicalDiversity());
    }

    private static void showTopWords() {
        requireText();
        int n = readInt("Cuantas palabras (N): ");
        System.out.print("Ignorar palabras vacias (el, de, que...)? (s/n): ");
        boolean ignore = in.nextLine().trim().equalsIgnoreCase("s");

        List<WordCount> top = analyzer.getTopWords(n, ignore);
        int position = 1;
        for (WordCount wc : top) {
            System.out.println(position + ". " + wc);
            position++;
        }
    }

    private static void searchWord() {
        requireText();
        System.out.print("Palabra: ");
        String word = in.nextLine();
        System.out.println("Aparece " + analyzer.getCount(word) + " veces.");
    }

    private static void showDistribution() {
        requireText();
        // Map.Entry = una pareja clave/valor del mapa
        for (Map.Entry<Integer, Integer> entry : analyzer.getLengthDistribution().entrySet()) {
            String bar = "";
            for (int i = 0; i < entry.getValue(); i++) {
                bar += "#";
            }
            System.out.println(entry.getKey() + " letras: " + bar + " (" + entry.getValue() + ")");
        }
    }

    // ---------- utilidades ----------

    /** Corta la operacion si aun no se cargo texto. */
    private static void requireText() {
        if (analyzer == null) {
            throw new IllegalArgumentException("Primero carga un texto (opcion 1).");
        }
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Introduce un numero valido.");
            }
        }
    }
}
```

**Nota sobre la barra `#`:** con textos largos la barra se vuelve enorme. Es un detalle visual aceptable en un ejercicio, pero en una versión real escalarías la longitud (ver pregunta 4 de la sección 6).

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `text.split("\\s+")` (separar por espacios) en vez de separar por "no letras".** Es lo primero que se le ocurre a todo el mundo y falla en silencio: `"Hola,"`, `"hola"` y `"(hola)"` serían tres palabras distintas, y las estadísticas saldrían mal sin ningún error visible. Separar por todo lo que no sea letra resuelve la puntuación de un golpe. El coste es que `don't` o `bien-estar` se parten en dos tokens, que es una limitación asumida.

**b) `TreeMap` para las frecuencias, o ordenar los `Map.Entry` directamente.** Con `TreeMap<String,Integer>` tendrías las palabras en orden alfabético gratis, pero eso no es lo que pide el ranking (ordenar por *valor*), y cada inserción pasa a O(log n). Ordenar `Map.Entry` sin lambdas obliga a escribir un `Comparator` como clase anónima, bastante más ruido que una clase `WordCount` con `Comparable`, que además reutiliza exactamente lo que ya practicaste con `Contact`. Donde sí compensa `TreeMap` es en la distribución por longitud, porque ahí el orden por clave *es* lo que quieres.

**Limitaciones que debes conocer:**

- `countSentences` se equivoca con abreviaturas (`Sr.`) y decimales (`3.14`).
- La lista de stop words es mínima y solo en español.
- Un texto enorme se guarda tres veces (cadena original, lista de palabras y mapa). Para ejercicio es irrelevante; en producción lo procesarías en streaming.

## 6. EXTENSIÓN SUGERIDA (solo para pensar, no implementar)

**Análisis de bigramas:** contar qué *pares* de palabras consecutivas aparecen más ("sistema operativo", "base de"...), para detectar expresiones frecuentes.

Preguntas para diseñarlo en papel:

1. ¿Qué usarías como clave del mapa: un `String` concatenado (`"sistema operativo"`), una clase `Bigram` propia o un `List<String>`? Si eliges clase propia, ¿qué dos métodos **debes** sobrescribir para que `HashMap` la encuentre, y qué pasa si olvidas uno?
2. ¿Podrías reutilizar `WordCount` para el ranking o necesitas otra clase? ¿Y si generalizas el nombre?
3. ¿Dónde se calcularía: dentro de `tokenize()` o en un método aparte? ¿Qué ventaja tiene cada opción respecto al coste de procesar el texto?
4. ¿Cómo afecta un texto de 10 palabras frente a uno de 100.000 a la memoria del mapa de bigramas, y a partir de qué punto limitarías el análisis a los pares que aparecen al menos 2 veces?
