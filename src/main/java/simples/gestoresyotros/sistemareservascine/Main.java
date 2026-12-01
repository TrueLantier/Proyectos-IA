package simples.gestoresyotros.sistemareservascine;

import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

// Capa de presentación: SOLO lee/imprime y delega todo en Cine.
public class Main {
    private static final Scanner in = new Scanner(System.in);
    private static final Cine cine = new Cine();

    public static void main(String[] args) {
        precargarDatos();
        int opcion = -1;
        while (opcion != 0) {
            mostrarMenu();
            opcion = leerEntero("Opcion: ");
            try {
                switch (opcion) {
                    case 1: listarFunciones(); break;
                    case 2: verSala(); break;
                    case 3: reservar(); break;
                    case 4: cancelar(); break;
                    case 5: misReservas(); break;
                    case 0: System.out.println("Hasta luego."); break;
                    default: System.out.println("Opcion invalida.");
                }
            } catch (ReservaException e) {
                // Único punto donde se traducen errores de negocio a mensajes de usuario.
                System.out.println("[!] " + e.getMessage());
            }
        }
    }

    private static void precargarDatos() {
        cine.crearFuncion(new Pelicula("Interestelar", 169, Clasificacion.MAYORES_12),
                "18:30", 5, 8, 10);
        cine.crearFuncion(new Pelicula("Coco", 105, Clasificacion.TODOS),
                "16:00", 4, 6, 7);
    }

    private static void mostrarMenu() {
        System.out.println("\n=== CINE ===");
        System.out.println("1. Ver funciones");
        System.out.println("2. Ver sala");
        System.out.println("3. Reservar");
        System.out.println("4. Cancelar reserva");
        System.out.println("5. Mis reservas");
        System.out.println("0. Salir");
    }

    private static void listarFunciones() {
        List<Funcion> funciones = cine.getFunciones();
        for (int i = 0; i < funciones.size(); i++) {
            System.out.println(funciones.get(i));
        }
    }

    private static void verSala() throws ReservaException {
        int id = leerEntero("ID de funcion: ");
        System.out.println(cine.buscarFuncion(id).mapaDeSala());
    }

    private static void reservar() throws ReservaException {
        listarFunciones();
        int id = leerEntero("ID de funcion: ");
        System.out.println(cine.buscarFuncion(id).mapaDeSala());
        System.out.print("Nombre del cliente: ");
        String cliente = in.nextLine();
        System.out.print("Asientos (ej: A1,A2,B3): ");
        String[] partes = in.nextLine().split(",");
        List<String> codigos = new ArrayList<String>();
        for (int i = 0; i < partes.length; i++) {
            codigos.add(partes[i]);
        }
        Reserva r = cine.reservar(id, cliente, codigos);
        System.out.println("Reserva creada: " + r);
    }

    private static void cancelar() throws ReservaException {
        System.out.print("Codigo de reserva: ");
        Reserva r = cine.cancelar(in.nextLine());
        System.out.println("Cancelada: " + r);
    }

    private static void misReservas() {
        System.out.print("Nombre del cliente: ");
        List<Reserva> lista = cine.reservasDe(in.nextLine());
        if (lista.isEmpty()) {
            System.out.println("Sin reservas.");
        }
        for (int i = 0; i < lista.size(); i++) {
            System.out.println(lista.get(i));
        }
    }

    // Lee una línea y la convierte a int; repite hasta que sea válida.
    // Se usa nextLine() siempre: mezclar nextInt() con nextLine() deja saltos de línea colgados.
    private static int leerEntero(String mensaje) {
        while (true) {
            System.out.print(mensaje);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Escribe un numero entero.");
            }
        }
    }
}
