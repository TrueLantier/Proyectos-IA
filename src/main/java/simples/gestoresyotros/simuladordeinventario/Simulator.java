package simples.gestoresyotros.simuladordeinventario;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Comportamiento de "clientes aleatorios". Separado de Inventory porque
 * es una politica de simulacion, no una regla del inventario.
 * Devuelve los eventos como texto; quien llame decide como mostrarlos.
 */
public class Simulator {

    public List<String> runDay(Inventory inventory, int customers, Random random) {
        List<String> events = new ArrayList<>();
        List<Product> catalog = inventory.listAll();
        if (catalog.isEmpty()) {
            events.add("No hay productos que simular.");
            return events;
        }

        int sales = 0;
        int lostSales = 0;

        for (int i = 1; i <= customers; i++) {
            Product product = catalog.get(random.nextInt(catalog.size()));
            int quantity = 1 + random.nextInt(5); // entre 1 y 5 unidades
            try {
                inventory.sell(product.getSku(), quantity);
                sales++;
                events.add("Cliente " + i + ": compra " + quantity + " x " + product.getName());
            } catch (InsufficientStockException e) {
                lostSales++;
                events.add("Cliente " + i + ": VENTA PERDIDA (" + e.getMessage() + ")");
            }
        }

        // Cierre: reponer todo lo que quedo bajo minimos
        events.add("--- Cierre de jornada ---");
        for (Product p : inventory.getLowStock()) {
            int quantity = Math.max(p.getMinStock() * 3, 10);
            inventory.restock(p.getSku(), quantity);
            events.add("Reposicion: +" + quantity + " de " + p.getName());
        }
        events.add("Ventas: " + sales + " | Perdidas: " + lostSales);
        return events;
    }
}
