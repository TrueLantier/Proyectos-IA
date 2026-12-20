package simples.gestoresyotros.simuladordeinventario;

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
