package simples.cli.herramientacli;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

final class WcCommand implements Command {

    private static final String USAGE = "uso: wc [-l] [-w] [-c] archivo...";

    @Override
    public int run(List<String> args) {
        ParsedArgs parsed;
        try {
            parsed = ParsedArgs.parse(args, "lwc");
        } catch (IllegalArgumentException e) {
            System.err.println("wc: " + e.getMessage());
            System.err.println(USAGE);
            return 2;
        }

        List<String> files = parsed.positionals();
        if (files.isEmpty()) {
            System.err.println(USAGE);
            return 2;
        }

        // Sin ningun flag se muestran las tres columnas.
        boolean noFlags = !parsed.has('l') && !parsed.has('w') && !parsed.has('c');
        boolean showLines = noFlags || parsed.has('l');
        boolean showWords = noFlags || parsed.has('w');
        boolean showChars = noFlags || parsed.has('c');

        // Lista (no Map<nombre, conteo>): si el usuario repite un archivo,
        // un Map pisaria la entrada y el resultado no coincidiria con lo pedido.
        List<FileCounts> results = new ArrayList<>();
        FileCounts total = new FileCounts("total");
        boolean hadError = false;

        for (String fileName : files) {
            try {
                FileCounts counts = countFile(fileName);
                results.add(counts);
                total.add(counts);
            } catch (IOException e) {
                Command.reportFileError("wc", fileName, e);
                hadError = true;
            }
        }

        // Cada caracter es >= 1 palabra y >= 1 salto de linea, asi que el total
        // de caracteres es siempre el numero mas largo: define el ancho de columna.
        int width = String.valueOf(total.getChars()).length();

        for (FileCounts counts : results) {
            printRow(counts, showLines, showWords, showChars, width);
        }
        if (files.size() > 1) {
            printRow(total, showLines, showWords, showChars, width);
        }

        return hadError ? 1 : 0;
    }

    /**
     * Maquina de estados de dos estados (dentro/fuera de palabra).
     * Se lee caracter a caracter porque readLine() descarta el '\n'
     * y wc necesita contarlo.
     */
    private FileCounts countFile(String fileName) throws IOException {
        FileCounts counts = new FileCounts(fileName);
        boolean inWord = false;

        try (BufferedReader reader = Files.newBufferedReader(Paths.get(fileName))) {
            int c;                                   // int, no char: read() devuelve -1 al final
            while ((c = reader.read()) != -1) {
                counts.addChar();
                if (c == '\n') {
                    counts.addLine();
                }
                if (Character.isWhitespace(c)) {
                    inWord = false;
                } else if (!inWord) {                // transicion espacio -> letra = palabra nueva
                    inWord = true;
                    counts.addWord();
                }
            }
        }
        return counts;
    }

    private void printRow(FileCounts counts, boolean showLines, boolean showWords,
                          boolean showChars, int width) {
        List<String> columns = new ArrayList<>();
        if (showLines) columns.add(pad(counts.getLines(), width));
        if (showWords) columns.add(pad(counts.getWords(), width));
        if (showChars) columns.add(pad(counts.getChars(), width));
        columns.add(counts.getName());
        System.out.println(String.join(" ", columns));
    }

    private String pad(long value, int width) {
        return String.format("%" + width + "d", value);   // alinea a la derecha
    }
}
