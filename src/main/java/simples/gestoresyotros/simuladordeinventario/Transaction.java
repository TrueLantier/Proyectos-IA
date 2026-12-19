package simples.gestoresyotros.simuladordeinventario;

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
