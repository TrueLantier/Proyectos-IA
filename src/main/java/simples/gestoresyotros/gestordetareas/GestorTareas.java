package simples.gestoresyotros.gestordetareas;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GestorTareas {

    public enum Filtro { TODAS, PENDIENTES, COMPLETADAS }

    private final List<Tarea> tareas;
    private int siguienteId;

    public GestorTareas(List<Tarea> iniciales) {
        // Copia defensiva: no compartimos la lista con quien nos la pasó.
        this.tareas = new ArrayList<>(iniciales);
        this.siguienteId = calcularSiguienteId();
    }

    // El id sale del máximo existente + 1 (no de tareas.size()+1: al borrar se repetirían ids).
    private int calcularSiguienteId() {
        int max = 0;
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() > max) {
                max = tareas.get(i).getId();
            }
        }
        return max + 1;
    }

    public Tarea agregar(String titulo, Prioridad prioridad) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new IllegalArgumentException("El título no puede estar vacío");
        }
        Tarea nueva = new Tarea(siguienteId, titulo.trim(), prioridad, false);
        siguienteId++;
        tareas.add(nueva);
        return nueva;
    }

    public boolean completar(int id) {
        Tarea tarea = buscarPorId(id);
        if (tarea == null) {
            return false;
        }
        tarea.marcarCompletada();
        return true;
    }

    public boolean eliminar(int id) {
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() == id) {
                // 'i' es int primitivo => remove(int index). Si fuera Integer, llamaría
                // a remove(Object) y buscaría por equals(). Trampa clásica de List.
                tareas.remove(i);
                return true;
            }
        }
        return false;
    }

    public List<Tarea> listar(Filtro filtro) {
        List<Tarea> resultado = new ArrayList<>();
        for (int i = 0; i < tareas.size(); i++) {
            Tarea t = tareas.get(i);
            boolean incluir;
            switch (filtro) {
                case PENDIENTES:
                    incluir = !t.isCompletada();
                    break;
                case COMPLETADAS:
                    incluir = t.isCompletada();
                    break;
                default:
                    incluir = true;
                    break;
            }
            if (incluir) {
                resultado.add(t);
            }
        }
        // Ordenamos la copia, nunca la lista interna: así el orden de creación se conserva.
        Collections.sort(resultado, new ComparadorPorPrioridad());
        return resultado;
    }

    public List<Tarea> buscar(String texto) {
        List<Tarea> resultado = new ArrayList<>();
        String aguja = texto.trim().toLowerCase();
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getTitulo().toLowerCase().contains(aguja)) {
                resultado.add(tareas.get(i));
            }
        }
        return resultado;
    }

    // Para persistir: copia en orden de creación (el repositorio no necesita acceso a la lista interna).
    public List<Tarea> todasEnOrdenDeCreacion() {
        return new ArrayList<>(tareas);
    }

    private Tarea buscarPorId(int id) {
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() == id) {
                return tareas.get(i);
            }
        }
        return null;
    }
}
