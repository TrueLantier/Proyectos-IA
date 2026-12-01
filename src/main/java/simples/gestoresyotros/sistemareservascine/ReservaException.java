package simples.gestoresyotros.sistemareservascine;

// Excepción propia (checked): obliga al llamador a decidir qué hacer ante
// un error de negocio (asiento ocupado, reserva inexistente, etc.).
public class ReservaException extends Exception {
    public ReservaException(String mensaje) {
        super(mensaje);
    }
}
