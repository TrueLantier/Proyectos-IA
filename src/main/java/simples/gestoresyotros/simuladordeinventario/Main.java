package simples.gestoresyotros.simuladordeinventario;

import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Scanner;

/** Capa de presentacion: menu, lectura de teclado y formato. */
public class Main {

    private static final Scanner in = new Scanner(System.in);
    private static final Inventory inventory = new Inventory();
    private static final Simulator simulator = new Simulator();
    // Para resultados reproducibles usa: new Random(42)
    private static final Random random = new Random();

    public static void main(String[] args) {
        loadSampleData();
        boolean running = true;
        while (running) {
            printMenu();
            String option = in.nextLine().trim();
            try {
                switch (option) {
                    case "1": addProduct();     break;
                    case "2": listProducts();   break;
                    case "3": sellProduct();    break;
                    case "4": restockProduct(); break;
                    case "5": showLowStock();   break;
                    case "6": showReports();    break;
                    case "7": showLog();        break;
                    case "8": simulateDay();    break;
                    case "0": running = false;  break;
                    default:  System.out.println("Opcion no valida.");
                }
            } catch (IllegalArgumentException e) {
                System.out.println("Error: " + e.getMessage());
            }
        }
        System.out.println("Hasta luego.");
    }

    private static void loadSampleData() {
        inventory.addProduct("P001", "Leche entera 1L", Category.DRINKS, 120, 40, 10);
        inventory.addProduct("P002", "Pan de molde", Category.FOOD, 185, 25, 8);
        inventory.addProduct("P003", "Detergente 2L", Category.CLEANING, 549, 12, 5);
        inventory.addProduct("P004", "Cafe molido 250g", Category.FOOD, 399, 15, 6);
        inventory.addProduct("P005", "Agua mineral 6x1.5L", Category.DRINKS, 235, 30, 10);
    }

    private static void printMenu() {
        System.out.println("\n=== SIMULADOR DE INVENTARIO ===");
        System.out.println("1. Anadir producto");
        System.out.println("2. Listar productos");
        System.out.println("3. Vender");
        System.out.println("4. Reponer");
        System.out.println("5. Stock bajo");
        System.out.println("6. Informes");
        System.out.println("7. Historial");
        System.out.println("8. Simular jornada");
        System.out.println("0. Salir");
        System.out.print("Opcion: ");
    }

    private static void addProduct() {
        String sku = readLine("SKU: ");
        String name = readLine("Nombre: ");
        Category category = readCategory();
        long price = readMoneyCents("Precio (ej. 2.50): ");
        int stock = readInt("Stock inicial: ");
        int min = readInt("Stock minimo: ");
        Product created = inventory.addProduct(sku, name, category, price, stock, min);
        System.out.println("Creado: " + created);
    }

    private static void listProducts() {
        printProducts(inventory.listAll());
    }

    private static void sellProduct() {
        String sku = readLine("SKU: ");
        int quantity = readInt("Cantidad: ");
        try {
            Transaction t = inventory.sell(sku, quantity);
            System.out.println("Venta registrada: " + t);
        } catch (InsufficientStockException e) {
            // Aqui SI sabemos que hacer: avisar y ofrecer lo disponible
            System.out.println("No se pudo vender. Disponibles: " + e.getAvailable());
        }
    }

    private static void restockProduct() {
        String sku = readLine("SKU: ");
        int quantity = readInt("Cantidad a reponer: ");
        System.out.println("Reposicion registrada: " + inventory.restock(sku, quantity));
    }

    private static void showLowStock() {
        printProducts(inventory.getLowStock());
    }

    private static void showReports() {
        System.out.println("Valor total inventario: " + Money.format(inventory.getTotalValueCents()));
        System.out.println("Valor por categoria:");
        for (Map.Entry<Category, Long> entry : inventory.getValueByCategory().entrySet()) {
            System.out.println("  " + entry.getKey().getLabel() + ": " + Money.format(entry.getValue()));
        }
        System.out.println("Ingresos por ventas: " + Money.format(inventory.getRevenueCents()));
    }

    private static void showLog() {
        List<Transaction> log = inventory.getLog();
        if (log.isEmpty()) {
            System.out.println("(sin movimientos)");
            return;
        }
        for (Transaction t : log) {
            System.out.println(t);
        }
    }

    private static void simulateDay() {
        int customers = readInt("Numero de clientes: ");
        for (String event : simulator.runDay(inventory, customers, random)) {
            System.out.println(event);
        }
    }

    // ---------- utilidades ----------

    private static void printProducts(List<Product> list) {
        if (list.isEmpty()) {
            System.out.println("(sin resultados)");
            return;
        }
        for (Product p : list) {
            System.out.println(p);
        }
    }

    /** Muestra las categorias numeradas. Aqui el for clasico encaja: necesitamos el indice. */
    private static Category readCategory() {
        Category[] values = Category.values();
        while (true) {
            for (int i = 0; i < values.length; i++) {
                System.out.println((i + 1) + ". " + values[i].getLabel());
            }
            int choice = readInt("Categoria: ");
            if (choice >= 1 && choice <= values.length) {
                return values[choice - 1];
            }
            System.out.println("Categoria fuera de rango.");
        }
    }

    private static String readLine(String prompt) {
        System.out.print(prompt);
        return in.nextLine();
    }

    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Introduce un numero entero valido.");
            }
        }
    }

    /** Convierte "2.50" (o "2,50") a 250 centimos. Redondea para evitar 249.999... */
    private static long readMoneyCents(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                double value = Double.parseDouble(in.nextLine().trim().replace(',', '.'));
                return Math.round(value * 100);
            } catch (NumberFormatException e) {
                System.out.println("Introduce un importe valido.");
            }
        }
    }
}
