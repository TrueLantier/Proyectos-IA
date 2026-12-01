package simples.gestoresyotros.sistemareservascine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Comprobante inmutable de una reserva ya confirmada.
public class Reserva {
    private final String codigo;
    private final Funcion funcion;
    private final String cliente;
    private final List<String> asientos;

    public Reserva(String codigo, Funcion funcion, String cliente, List<String> asientos) {
        this.codigo = codigo;
        this.funcion = funcion;
        this.cliente = cliente;
        // Copia defensiva: si el llamador modifica su lista después, no nos afecta.
        this.asientos = new ArrayList<String>(asientos);
    }

    public int getTotal() {
        return funcion.getPrecio() * asientos.size();
    }

    public String getCodigo() { return codigo; }
    public Funcion getFuncion() { return funcion; }
    public String getCliente() { return cliente; }

    // Vista de solo lectura: quien la reciba no puede hacer add()/remove().
    public List<String> getAsientos() {
        return Collections.unmodifiableList(asientos);
    }

    @Override
    public String toString() {
        return codigo + " | " + cliente + " | " + funcion.getPelicula().getTitulo()
                + " " + funcion.getHorario() + " | asientos " + asientos
                + " | total $" + getTotal();
    }
}
