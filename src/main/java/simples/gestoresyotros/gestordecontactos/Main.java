package simples.gestoresyotros.gestordecontactos;

import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Capa de presentacion: menu, lectura de teclado y mensajes.
 * Toda la logica vive en ContactBook.
 */
public class Main {

    private static final Scanner in = new Scanner(System.in);
    private static final ContactBook book = new ContactBook();

    public static void main(String[] args) {
        boolean running = true;
        while (running) {
            printMenu();
            String option = in.nextLine().trim();
            try {
                switch (option) {
                    case "1": addContact();    break;
                    case "2": listContacts();  break;
                    case "3": findContact();   break;
                    case "4": searchContacts(); break;
                    case "5": updateContact(); break;
                    case "6": deleteContact(); break;
                    case "0": running = false; break;
                    default:  System.out.println("Opcion no valida.");
                }
            } catch (IllegalArgumentException e) {
                // Errores de validacion lanzados por ContactBook
                System.out.println("Error: " + e.getMessage());
            }
        }
        System.out.println("Hasta luego.");
    }

    private static void printMenu() {
        System.out.println("\n=== GESTOR DE CONTACTOS (" + book.size() + ") ===");
        System.out.println("1. Anadir");
        System.out.println("2. Listar todos");
        System.out.println("3. Buscar por ID");
        System.out.println("4. Buscar por nombre");
        System.out.println("5. Actualizar");
        System.out.println("6. Eliminar");
        System.out.println("0. Salir");
        System.out.print("Opcion: ");
    }

    private static void addContact() {
        String name = readLine("Nombre: ");
        String phone = readLine("Telefono: ");
        String email = readLine("Email (opcional): ");
        Contact created = book.add(name, phone, email);
        System.out.println("Creado: " + created);
    }

    private static void listContacts() {
        printList(book.listAll());
    }

    private static void findContact() {
        int id = readInt("ID: ");
        Optional<Contact> found = book.findById(id);
        if (found.isPresent()) {
            System.out.println(found.get());
        } else {
            System.out.println("No existe un contacto con ID " + id);
        }
    }

    private static void searchContacts() {
        printList(book.searchByName(readLine("Texto a buscar: ")));
    }

    private static void updateContact() {
        int id = readInt("ID a actualizar: ");
        Optional<Contact> found = book.findById(id);
        if (!found.isPresent()) {
            System.out.println("No existe un contacto con ID " + id);
            return;
        }
        Contact current = found.get();
        System.out.println("Actual: " + current + "  (Enter = mantener)");

        String name = readLine("Nuevo nombre: ");
        String phone = readLine("Nuevo telefono: ");
        String email = readLine("Nuevo email: ");

        // Enter vacio => conservamos el valor actual
        if (name.trim().isEmpty())  name = current.getName();
        if (phone.trim().isEmpty()) phone = current.getPhone();
        if (email.trim().isEmpty()) email = current.getEmail();

        book.update(id, name, phone, email);
        System.out.println("Actualizado.");
    }

    private static void deleteContact() {
        int id = readInt("ID a eliminar: ");
        System.out.println(book.delete(id) ? "Eliminado." : "No existe ese ID.");
    }

    // ---------- utilidades de entrada/salida ----------

    private static void printList(List<Contact> list) {
        if (list.isEmpty()) {
            System.out.println("(sin resultados)");
            return;
        }
        for (Contact c : list) {   // for-each: "para cada Contact c dentro de list"
            System.out.println(c);
        }
    }

    private static String readLine(String prompt) {
        System.out.print(prompt);
        return in.nextLine();
    }

    /** Repite hasta que el usuario escriba un entero valido. */
    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Introduce un numero valido.");
            }
        }
    }
}
