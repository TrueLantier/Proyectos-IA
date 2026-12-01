package simples.gestoresyotros.analizadordetexto;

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
