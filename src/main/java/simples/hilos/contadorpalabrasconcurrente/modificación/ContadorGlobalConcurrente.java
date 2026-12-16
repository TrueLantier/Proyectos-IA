package simples.hilos.contadorpalabrasconcurrente.modificación;

import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public class ContadorGlobalConcurrente {

    private final ConcurrentHashMap<String, Integer> total = new ConcurrentHashMap<>();

    /**
     * Suma un mapa parcial al global. ConcurrentHashMap.merge es ATÓMICO por clave,
     * así que no hace falta synchronized: los hilos no se bloquean entre sí.
     */
    public void fusionar(Map<String, Integer> parcial) {
        for (Map.Entry<String, Integer> e : parcial.entrySet()) {
            total.merge(e.getKey(), e.getValue(), Integer::sum);
        }
    }

    public int cantidadDe(String palabra) {
        return total.getOrDefault(palabra, 0);   // lectura sin bloqueo
    }

    public int palabrasDistintas() {
        return total.size();
    }

    public int totalPalabras() {
        int suma = 0;
        for (int v : total.values()) suma += v;
        return suma;
    }

    public String[] topN(int n) {
        String[] claves = total.keySet().toArray(new String[0]);
        Arrays.sort(claves);                                   // desempate determinista
        boolean[] usada = new boolean[claves.length];
        int limite = Math.min(n, claves.length);
        String[] resultado = new String[limite];

        for (int k = 0; k < limite; k++) {
            int mejor = -1;
            for (int i = 0; i < claves.length; i++) {
                if (!usada[i] && (mejor == -1 || total.get(claves[i]) > total.get(claves[mejor]))) {
                    mejor = i;
                }
            }
            usada[mejor] = true;
            resultado[k] = claves[mejor];
        }
        return resultado;
    }

    public boolean igualA(ContadorGlobalConcurrente otro) {
        if (total.size() != otro.palabrasDistintas()) return false;
        for (Map.Entry<String, Integer> e : total.entrySet()) {
            if (e.getValue() != otro.cantidadDe(e.getKey())) return false;
        }
        return true;
    }
}