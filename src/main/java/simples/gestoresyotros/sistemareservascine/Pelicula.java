package simples.gestoresyotros.sistemareservascine;

// Clase inmutable: todos los campos son final y no hay setters.
public class Pelicula {
    private final String titulo;
    private final int duracionMin;
    private final Clasificacion clasificacion;

    public Pelicula(String titulo, int duracionMin, Clasificacion clasificacion) {
        this.titulo = titulo;
        this.duracionMin = duracionMin;
        this.clasificacion = clasificacion;
    }

    public String getTitulo() { return titulo; }

    @Override
    public String toString() {
        return titulo + " (" + duracionMin + " min, " + clasificacion + ")";
    }
}
