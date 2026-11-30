# Mini proyecto: Simulador de inventario de tienda

**Conceptos a practicar:** `enum` con atributos, excepciones propias (checked), `HashMap` + `ArrayList`, `EnumMap`, `Random` con semilla, invariantes de dominio (quién protege qué) y dinero sin `double`. Sin archivos, sin lambdas ni streams.

---

## 1. DESCRIPCIÓN

Aplicación de consola que gestiona el stock de una tienda: alta de productos, ventas, reposición, alertas de stock bajo e informes de valor. Incluye un **simulador de jornada**: llegan N clientes que compran productos al azar, algunas ventas fallan por falta de stock y al cerrar el día se repone automáticamente lo que quedó bajo mínimos.

## 2. REQUISITOS FUNCIONALES

- Alta de producto (SKU único, nombre, categoría, precio, stock inicial y stock mínimo).
- Vender y reponer unidades. Una venta nunca puede dejar el stock en negativo.
- Listar productos ordenados por nombre y listar los de stock bajo (`stock <= mínimo`).
- Informes: valor total del inventario, valor por categoría e ingresos acumulados por ventas.
- Historial de movimientos (ventas y reposiciones) en orden cronológico.
- Simular una jornada con N clientes y mostrar qué ocurrió.
- El dinero se guarda en céntimos (`long`) y la entrada inválida no rompe el programa.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de seguir)

Son **8 archivos**, pero casi todos son muy pequeños. Antes de bajar, responde:

1. "Stock negativo" es una regla que **nunca** debe violarse. ¿La vigila `Main`, `Inventory` o el propio `Product`? ¿Qué pasa si mañana otra clase modifica el stock directamente?
2. Una venta fallida por falta de stock, ¿es un `return false`, un `null` o una excepción? ¿Qué diferencia hay para quien llama si **no puede ignorarla** (checked) frente a si puede (boolean o unchecked)?
3. La categoría (comida, bebidas...), ¿la guardarías como `String`, como `int` o como `enum`? Piensa en qué pasa si escribes `"Bebidas"` en un sitio y `"bebidas"` en otro.
4. Cada venta y reposición debe quedar registrada. ¿Qué clase lo registra y qué estructura usas para que el orden cronológico sea gratis? ¿Debería quien lo consulta poder borrar entradas del historial?
5. El simulador, ¿vive dentro de `Inventory` o es otra clase? Pregúntate qué razones tiene `Inventory` para cambiar, y si "cómo se comportan los clientes aleatorios" es una de ellas.
6. ¿Por qué `double` es mala idea para guardar precios? Prueba mentalmente `0.1 + 0.2` y piensa en qué pasaría sumando miles de ventas.

## 4. CÓDIGO COMPLETO

### `Category.java`

```java
/** Categorias cerradas: el compilador impide valores inventados. */
public enum Category {
    FOOD("Alimentacion"),
    DRINKS("Bebidas"),
    CLEANING("Limpieza"),
    OTHER("Otros");

    private final String label; // un enum puede tener campos y metodos

    Category(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
```

### `InsufficientStockException.java`

```java
/**
 * Excepcion CHECKED (extiende Exception, no RuntimeException):
 * el compilador obliga a quien llame a vender a decidir que hacer si falla.
 * Lleva datos utiles para construir un mensaje claro.
 */
public class InsufficientStockException extends Exception {

    private final String sku;
    private final int requested;
    private final int available;

    public InsufficientStockException(String sku, int requested, int available) {
        super("Stock insuficiente de " + sku + ": pedidas " + requested
                + ", disponibles " + available);
        this.sku = sku;
        this.requested = requested;
        this.available = available;
    }

    public String getSku() { return sku; }
    public int getRequested() { return requested; }
    public int getAvailable() { return available; }
}
```

### `Money.java`

```java
/** Utilidad para mostrar dinero guardado en centimos. Solo formatea. */
public final class Money {

    private Money() { } // clase de utilidad: no se instancia

    public static String format(long cents) {
        String sign = cents < 0 ? "-" : "";
        long abs = Math.abs(cents);
        // %02d => siempre dos digitos en los centimos (5 -> "05")
        return String.format("%s%d.%02d", sign, abs / 100, abs % 100);
    }
}
```

### `Product.java`

```java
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
```

### `Transaction.java`

```java
/** Registro inmutable de un movimiento. Todo final: una vez escrito, no se edita. */
public class Transaction {

    public enum Type { SALE, RESTOCK } // enum anidado: solo tiene sentido aqui

    private final int id;
    private final Type type;
    private final String sku;
    private final int quantity;
    private final long totalCents; // cantidad * precio (en RESTOCK es solo valor de referencia)

    public Transaction(int id, Type type, String sku, int quantity, long totalCents) {
        this.id = id;
        this.type = type;
        this.sku = sku;
        this.quantity = quantity;
        this.totalCents = totalCents;
    }

    public Type getType() { return type; }
    public long getTotalCents() { return totalCents; }

    @Override
    public String toString() {
        return String.format("#%03d %-8s %-6s x%-3d %10s",
                id, type, sku, quantity, Money.format(totalCents));
    }
}
```

### `Inventory.java`

```java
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
```

### `Simulator.java`

```java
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
```

### `Main.java`

```java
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
```

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `double` para los precios.** Es lo primero que se escribe y es incorrecto para dinero: `0.1 + 0.2` da `0.30000000000000004`, y esos errores se acumulan al sumar miles de ventas. Guardar céntimos en `long` hace que toda la aritmética interna sea exacta. La única conversión con decimales ocurre en la frontera (`readMoneyCents`), y ahí el `Math.round` la neutraliza. En producción usarías `BigDecimal`, pero para este nivel los céntimos enseñan el mismo principio con menos ruido.

**b) `boolean sell(...)` o excepción *unchecked* para la venta fallida.** Con `boolean` el llamador puede ignorar el `false` sin que el compilador diga nada, y además pierdes la información (¿cuántas había?). Con una `RuntimeException` pasa algo parecido: nadie te obliga a pensar en ella. Una excepción *checked* convierte "puede no haber stock" en parte del contrato del método. Fíjate en cómo `Simulator` la trata como un evento normal (venta perdida) y `Main` como un mensaje al usuario: cada llamador decide su política.

**c) Validar el stock en `Inventory` en vez de en `Product`.** Funcionaría hoy, pero la regla quedaría protegida solo mientras todo el mundo pase por `Inventory`. Al vivir en `Product`, la invariante es imposible de violar desde fuera.

**Limitaciones que debes conocer:**

- No es seguro para hilos (nada está sincronizado). Si ya viste concurrencia básica, intenta predecir qué se rompe con dos ventas simultáneas del mismo producto.
- `getLog()` devuelve una vista no modificable, pero los `Transaction` son inmutables precisamente para que esa protección sea completa.
- El historial crece sin límite en memoria.

## 6. EXTENSIÓN SUGERIDA (solo para pensar, no implementar)

**Pedidos con varias líneas, "todo o nada":** un cliente compra 3 productos distintos en un mismo pedido. Si **alguna** línea falla por falta de stock, no debe venderse ninguna.

Preguntas para diseñarlo en papel:

1. ¿Qué clases nuevas necesitas (`Order`, `OrderLine`...) y de quién serían dueñas las reglas del pedido?
2. Si vendes la línea 1 y la 2 falla, ya has restado stock de la 1. ¿Qué dos estrategias se te ocurren: **comprobar todo antes de tocar nada**, o **ir vendiendo y deshacer lo hecho si algo falla**? ¿Cuál es más simple y cuál más frágil?
3. ¿Cuántas `Transaction` registrarías: una por línea o una por pedido? ¿Cómo afecta eso al informe de ingresos?
4. Si el mismo SKU aparece dos veces en el pedido (2 + 3 unidades), ¿qué pasa con la comprobación previa si miras cada línea por separado con stock 4?
5. ¿Tendría sentido que `removeStock` aceptara una lista, o debería seguir operando sobre un producto y quedar la coordinación en `Inventory`?
