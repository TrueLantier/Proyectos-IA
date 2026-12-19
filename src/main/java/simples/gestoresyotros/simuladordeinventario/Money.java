package simples.gestoresyotros.simuladordeinventario;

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
