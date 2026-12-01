package simples.gestoresyotros.sistemareservascine;

import java.util.HashSet;
import java.util.Set;

// Una proyección concreta: película + horario + sala. Es la DUEÑA del estado
// de ocupación de sus asientos, así que la regla "no hay doble reserva" vive aquí.
public class Funcion {
    private final int id;
    private final Pelicula pelicula;
    private final String horario;
    private final int filas;      // filas A, B, C...
    private final int columnas;   // asientos 1..columnas
    private final int precio;     // por asiento, en entero (nada de double para dinero)

    // Set: sin duplicados y contains() en O(1). Guardamos códigos como "B7".
    private final Set<String> ocupados = new HashSet<String>();

    public Funcion(int id, Pelicula pelicula, String horario,
                   int filas, int columnas, int precio) {
        this.id = id;
        this.pelicula = pelicula;
        this.horario = horario;
        this.filas = filas;
        this.columnas = columnas;
        this.precio = precio;
    }

    // Normaliza la entrada del usuario: " b7 " -> "B7"
    public static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.trim().toUpperCase();
    }

    // ¿El código existe en esta sala? (formato letra + número dentro de rango)
    public boolean asientoValido(String codigo) {
        if (codigo.length() < 2) {
            return false;
        }
        char fila = codigo.charAt(0);
        if (fila < 'A' || fila >= 'A' + filas) {
            return false;
        }
        int numero;
        try {
            numero = Integer.parseInt(codigo.substring(1));
        } catch (NumberFormatException e) {
            return false;
        }
        return numero >= 1 && numero <= columnas;
    }

    public boolean estaOcupado(String codigo) {
        return ocupados.contains(codigo);
    }

    // Sin "public": solo el código del mismo paquete (Cine) puede mutar la ocupación.
    // (En un proyecto real usarías un paquete propio para que esto tenga efecto.)
    void ocupar(String codigo) { ocupados.add(codigo); }
    void liberar(String codigo) { ocupados.remove(codigo); }

    // Dibuja la sala. Devuelve String (no imprime): la vista decide qué hacer con él.
    public String mapaDeSala() {
        StringBuilder sb = new StringBuilder();
        sb.append("     ");
        for (int c = 1; c <= columnas; c++) {
            sb.append(String.format("%3d", c));
        }
        sb.append("\n");
        for (int f = 0; f < filas; f++) {
            char letra = (char) ('A' + f);
            sb.append("  ").append(letra).append("  ");
            for (int c = 1; c <= columnas; c++) {
                String codigo = "" + letra + c;
                sb.append(ocupados.contains(codigo) ? "  X" : "  .");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    public int getId() { return id; }
    public int getPrecio() { return precio; }
    public Pelicula getPelicula() { return pelicula; }
    public String getHorario() { return horario; }

    @Override
    public String toString() {
        return "[" + id + "] " + pelicula + " - " + horario + " - $" + precio;
    }
}
