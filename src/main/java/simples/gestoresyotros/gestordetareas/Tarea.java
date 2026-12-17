package simples.gestoresyotros.gestordetareas;

import java.util.regex.Pattern;

public class Tarea {

    // Formato en disco, una tarea por línea:  id|completada|prioridad|titulo
    private static final String SEPARADOR = "|";
    private static final int CAMPOS = 4;

    private final int id;
    private final String titulo;
    private final Prioridad prioridad;
    private boolean completada; // único estado mutable

    public Tarea(int id, String titulo, Prioridad prioridad, boolean completada) {
        this.id = id;
        this.titulo = titulo;
        this.prioridad = prioridad;
        this.completada = completada;
    }

    public int getId() { return id; }
    public String getTitulo() { return titulo; }
    public Prioridad getPrioridad() { return prioridad; }
    public boolean isCompletada() { return completada; }

    public void marcarCompletada() {
        this.completada = true;
    }

    // Serialización: la tarea sabe cómo escribirse...
    public String aLinea() {
        return id + SEPARADOR + completada + SEPARADOR + prioridad.name() + SEPARADOR + titulo;
    }

    // ...y cómo reconstruirse. Lanza IllegalArgumentException si la línea está corrupta.
    public static Tarea desdeLinea(String linea) {
        // El límite CAMPOS hace que el título (último campo) pueda contener '|' sin romper el parseo.
        // Pattern.quote porque '|' es un metacarácter en regex.
        String[] partes = linea.split(Pattern.quote(SEPARADOR), CAMPOS);
        if (partes.length != CAMPOS) {
            throw new IllegalArgumentException("se esperaban " + CAMPOS + " campos: " + linea);
        }

        int id;
        try {
            id = Integer.parseInt(partes[0]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("id inválido: " + partes[0]);
        }

        // Estricto a propósito: Boolean.parseBoolean devuelve false para CUALQUIER basura.
        boolean completada;
        if (partes[1].equals("true")) {
            completada = true;
        } else if (partes[1].equals("false")) {
            completada = false;
        } else {
            throw new IllegalArgumentException("estado inválido: " + partes[1]);
        }

        Prioridad prioridad = Prioridad.desdeTexto(partes[2]);
        if (prioridad == null) {
            throw new IllegalArgumentException("prioridad inválida: " + partes[2]);
        }

        return new Tarea(id, partes[3], prioridad, completada);
    }

    @Override
    public String toString() {
        String marca = completada ? "[x]" : "[ ]";
        return marca + " #" + id + " (" + prioridad + ") " + titulo;
    }
}
