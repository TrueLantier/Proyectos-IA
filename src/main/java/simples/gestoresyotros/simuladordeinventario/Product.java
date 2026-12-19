package simples.gestoresyotros.simuladordeinventario;

/**
 * Producto + proteccion de su propia invariante: el stock nunca es negativo.
 * Como el campo 'stock' es privado y solo se cambia por addStock/removeStock,
 * NINGUNA otra clase puede romper la regla aunque quiera.
 */
public class Product implements Comparable<Product> {

    private final String sku;          // identificador, no cambia
    private final String name;
    private final Category category;
    private final long priceCents;
    private final int minStock;        // umbral de alerta
    private int stock;                 // lo unico que cambia con el uso normal

    public Product(String sku, String name, Category category,
                   long priceCents, int stock, int minStock) {
        if (sku == null || sku.trim().isEmpty()) {
            throw new IllegalArgumentException("El SKU es obligatorio.");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre es obligatorio.");
        }
        if (category == null) {
            throw new IllegalArgumentException("La categoria es obligatoria.");
        }
        if (priceCents <= 0) {
            throw new IllegalArgumentException("El precio debe ser mayor que 0.");
        }
        if (stock < 0 || minStock < 0) {
            throw new IllegalArgumentException("Stock y minimo no pueden ser negativos.");
        }
        this.sku = sku.trim().toUpperCase();
        this.name = name.trim();
        this.category = category;
        this.priceCents = priceCents;
        this.stock = stock;
        this.minStock = minStock;
    }

    public String getSku() { return sku; }
    public String getName() { return name; }
    public Category getCategory() { return category; }
    public long getPriceCents() { return priceCents; }
    public int getStock() { return stock; }
    public int getMinStock() { return minStock; }

    public void addStock(int quantity) {
        if (quantity <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que 0.");
        }
        stock += quantity;
    }

    /** Lanza excepcion checked si no hay suficiente. Si falla, el stock no cambia. */
    public void removeStock(int quantity) throws InsufficientStockException {
        if (quantity <= 0) {
            throw new IllegalArgumentException("La cantidad debe ser mayor que 0.");
        }
        if (quantity > stock) {
            throw new InsufficientStockException(sku, quantity, stock);
        }
        stock -= quantity;
    }

    public boolean isLowStock() {
        return stock <= minStock;
    }

    public long getStockValueCents() {
        return priceCents * stock;
    }

    /** Orden natural: alfabetico por nombre. */
    @Override
    public int compareTo(Product other) {
        return this.name.compareToIgnoreCase(other.name);
    }

    @Override
    public String toString() {
        return String.format("%-6s %-20s %-13s %8s  stock:%4d (min %d)%s",
                sku, name, category.getLabel(), Money.format(priceCents),
                stock, minStock, isLowStock() ? "  [BAJO]" : "");
    }
}
