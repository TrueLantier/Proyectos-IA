package simples.gestoresyotros.gestordetareas;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static final String ARCHIVO = "tareas.txt";

    public static void main(String[] args) {
        RepositorioTareas repo = new RepositorioTareas(ARCHIVO);

        GestorTareas gestor;
        try {
            gestor = new GestorTareas(repo.cargar());
        } catch (IOException e) {
            // Si no podemos leer, no arrancamos: seguir y luego guardar pisaría datos existentes.
            System.err.println("No se pudo leer " + ARCHIVO + ": " + e.getMessage());
            return;
        }

        Scanner teclado = new Scanner(System.in);
        boolean salir = false;

        while (!salir && teclado.hasNextLine()) { // hasNextLine: tolera Ctrl+D sin explotar
            mostrarMenu();
            String opcion = teclado.nextLine().trim();

            switch (opcion) {
                case "1":
                    accionAgregar(teclado, gestor, repo);
                    break;
                case "2":
                    imprimir(gestor.listar(GestorTareas.Filtro.TODAS));
                    break;
                case "3":
                    imprimir(gestor.listar(GestorTareas.Filtro.PENDIENTES));
                    break;
                case "4":
                    imprimir(gestor.listar(GestorTareas.Filtro.COMPLETADAS));
                    break;
                case "5":
                    accionCompletar(teclado, gestor, repo);
                    break;
                case "6":
                    accionEliminar(teclado, gestor, repo);
                    break;
                case "7":
                    System.out.print("Texto a buscar: ");
                    imprimir(gestor.buscar(teclado.nextLine()));
                    break;
                case "0":
                    salir = true;
                    break;
                default:
                    System.out.println("Opción no válida.");
                    break;
            }
        }
        System.out.println("¡Hasta luego!");
    }

    private static void mostrarMenu() {
        System.out.println();
        System.out.println("=== TODO ===");
        System.out.println("1) Agregar        2) Listar todas");
        System.out.println("3) Pendientes     4) Completadas");
        System.out.println("5) Completar      6) Eliminar");
        System.out.println("7) Buscar         0) Salir");
        System.out.print("> ");
    }

    private static void accionAgregar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        System.out.print("Título: ");
        String titulo = teclado.nextLine();
        System.out.print("Prioridad (BAJA/MEDIA/ALTA): ");
        Prioridad prioridad = Prioridad.desdeTexto(teclado.nextLine());

        if (prioridad == null) {
            System.out.println("Prioridad inválida.");
            return;
        }
        try {
            Tarea creada = gestor.agregar(titulo, prioridad);
            guardar(repo, gestor);
            System.out.println("Creada: " + creada);
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void accionCompletar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        int id = leerId(teclado);
        if (id == -1) {
            return;
        }
        if (gestor.completar(id)) {
            guardar(repo, gestor);
            System.out.println("Tarea #" + id + " completada.");
        } else {
            System.out.println("No existe la tarea #" + id);
        }
    }

    private static void accionEliminar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        int id = leerId(teclado);
        if (id == -1) {
            return;
        }
        if (gestor.eliminar(id)) {
            guardar(repo, gestor);
            System.out.println("Tarea #" + id + " eliminada.");
        } else {
            System.out.println("No existe la tarea #" + id);
        }
    }

    // Devuelve -1 si la entrada no es válida (los ids reales empiezan en 1, así que no choca).
    // Leemos con nextLine() + parseInt, no nextInt(): nextInt deja el '\n' pendiente en el buffer.
    private static int leerId(Scanner teclado) {
        System.out.print("ID: ");
        try {
            return Integer.parseInt(teclado.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("ID inválido.");
            return -1;
        }
    }

    // Guardamos tras CADA cambio: si el programa muere, no se pierde nada.
    private static void guardar(RepositorioTareas repo, GestorTareas gestor) {
        try {
            repo.guardar(gestor.todasEnOrdenDeCreacion());
        } catch (IOException e) {
            System.out.println("ADVERTENCIA: no se pudo guardar: " + e.getMessage());
        }
    }

    private static void imprimir(List<Tarea> lista) {
        if (lista.isEmpty()) {
            System.out.println("(sin resultados)");
            return;
        }
        for (int i = 0; i < lista.size(); i++) {
            System.out.println(lista.get(i));
        }
    }
}
