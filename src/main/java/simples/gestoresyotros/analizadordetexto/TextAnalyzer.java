package simples.gestoresyotros.analizadordetexto;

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
