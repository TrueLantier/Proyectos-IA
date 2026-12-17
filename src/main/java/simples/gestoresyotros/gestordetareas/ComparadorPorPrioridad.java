package simples.gestoresyotros.gestordetareas;

import java.util.Comparator;

// ALTA primero; a igual prioridad, la más antigua (id menor) primero.
public class ComparadorPorPrioridad implements Comparator<Tarea> {

    @Override
    public int compare(Tarea a, Tarea b) {
        // Orden descendente: invertimos los operandos.
        int porPrioridad = Integer.compare(b.getPrioridad().ordinal(), a.getPrioridad().ordinal());
        if (porPrioridad != 0) {
            return porPrioridad;
        }
        // Desempate determinista. Sin esto el orden entre iguales dependería de la inserción.
        return Integer.compare(a.getId(), b.getId());
    }
}
