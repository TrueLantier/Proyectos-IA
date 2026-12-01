package simples.gestoresyotros.analizadordetexto;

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
