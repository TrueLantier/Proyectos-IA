package simples.hilos.contadorpalabrasconcurrente;

/** Utilidad sin estado: segura de llamar desde cualquier hilo. */
public class Normalizador {

    public static String[] dividir(String texto) {
        // \\p{L} = cualquier letra (incluye tildes y ñ). Todo lo demas pasa a espacio.
        String limpio = texto.toLowerCase().replaceAll("[^\\p{L}]+", " ").trim();
        if (limpio.length() == 0) {
            return new String[0]; // "".split(" ") devolvería [""] y contaría una palabra vacía
        }
        return limpio.split(" ");
    }
}
