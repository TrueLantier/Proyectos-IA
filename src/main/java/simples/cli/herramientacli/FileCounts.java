package simples.cli.herramientacli;

/** Contadores de un archivo (o del total). Agrupa tres numeros que viajan juntos. */
final class FileCounts {

    private final String name;
    private long lines;
    private long words;
    private long chars;

    FileCounts(String name) {
        this.name = name;
    }

    void addLine() { lines++; }
    void addWord() { words++; }
    void addChar() { chars++; }

    void add(FileCounts other) {
        lines += other.lines;
        words += other.words;
        chars += other.chars;
    }

    String getName() { return name; }
    long getLines() { return lines; }
    long getWords() { return words; }
    long getChars() { return chars; }
}
