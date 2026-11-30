package simples.hilos.contadorpalabrasconcurrente;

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
