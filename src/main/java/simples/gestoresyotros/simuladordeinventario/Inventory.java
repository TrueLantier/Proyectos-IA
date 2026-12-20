package simples.gestoresyotros.simuladordeinventario;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Coordina productos y movimientos. No imprime ni lee teclado.
 * Clave del mapa: el SKU (estable y unico), siempre normalizado a mayusculas.
 */
public class Inventory {

    private final Map<String, Product> products = new HashMap<>();
    private final List<Transaction> log = new ArrayList<>(); // orden de insercion = cronologico
    private int nextTransactionId = 1;

    private String normalize(String sku) {
        return sku == null ? "" : sku.trim().toUpperCase();
    }

    /** Busca o lanza: evita repetir el "si es null..." en cada metodo. */
    private Product getOrThrow(String sku) {
        Product product = products.get(normalize(sku));
        if (product == null) {
            throw new IllegalArgumentException("No existe el producto " + normalize(sku));
        }
        return product;
    }

    public Product addProduct(String sku, String name, Category category,
                              long priceCents, int stock, int minStock) {
        if (products.containsKey(normalize(sku))) {
            throw new IllegalArgumentException("Ya existe el SKU " + normalize(sku));
        }
        Product product = new Product(sku, name, category, priceCents, stock, minStock);
        products.put(product.getSku(), product);
        return product;
    }

    public Optional<Product> findBySku(String sku) {
        return Optional.ofNullable(products.get(normalize(sku)));
    }

    /** Si removeStock lanza excepcion, la linea de log NO se ejecuta. */
    public Transaction sell(String sku, int quantity) throws InsufficientStockException {
        Product product = getOrThrow(sku);
        product.removeStock(quantity);
        Transaction t = new Transaction(nextTransactionId++, Transaction.Type.SALE,
                product.getSku(), quantity, product.getPriceCents() * quantity);
        log.add(t);
        return t;
    }

    public Transaction restock(String sku, int quantity) {
        Product product = getOrThrow(sku);
        product.addStock(quantity);
        Transaction t = new Transaction(nextTransactionId++, Transaction.Type.RESTOCK,
                product.getSku(), quantity, product.getPriceCents() * quantity);
        log.add(t);
        return t;
    }

    public List<Product> listAll() {
        List<Product> list = new ArrayList<>(products.values());
        Collections.sort(list);
        return list;
    }

    public List<Product> getLowStock() {
        List<Product> result = new ArrayList<>();
        for (Product p : listAll()) {
            if (p.isLowStock()) {
                result.add(p);
            }
        }
        return result;
    }

    public long getTotalValueCents() {
        long total = 0;
        for (Product p : products.values()) {
            total += p.getStockValueCents();
        }
        return total;
    }

    /** EnumMap: mapa optimizado para claves enum; ademas itera en orden de declaracion. */
    public Map<Category, Long> getValueByCategory() {
        Map<Category, Long> result = new EnumMap<>(Category.class);
        for (Category c : Category.values()) {
            result.put(c, 0L); // todas las categorias aparecen, aunque valgan 0
        }
        for (Product p : products.values()) {
            result.put(p.getCategory(), result.get(p.getCategory()) + p.getStockValueCents());
        }
        return result;
    }

    public long getRevenueCents() {
        long total = 0;
        for (Transaction t : log) {
            if (t.getType() == Transaction.Type.SALE) {
                total += t.getTotalCents();
            }
        }
        return total;
    }

    /** Vista de solo lectura: quien consulta no puede modificar el historial. */
    public List<Transaction> getLog() {
        return Collections.unmodifiableList(log);
    }
}
