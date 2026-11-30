package simples.gestoresyotros.sistemareservascine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Capa de lógica de negocio. NO usa Scanner ni System.out:
// por eso se podría probar sin consola o reutilizar con otra interfaz.
public class Cine {
    private final List<Funcion> funciones = new ArrayList<Funcion>();

    // Map por código: buscar/cancelar sin recorrer. LinkedHashMap conserva el orden de inserción.
    private final Map<String, Reserva> reservas = new LinkedHashMap<String, Reserva>();

    private int siguienteIdFuncion = 1;
    private int siguienteNumeroReserva = 1;

    public Funcion crearFuncion(Pelicula pelicula, String horario,
                                int filas, int columnas, int precio) {
        Funcion f = new Funcion(siguienteIdFuncion++, pelicula, horario, filas, columnas, precio);
        funciones.add(f);
        return f;
    }

    // Devolvemos vista de solo lectura para que nadie rompa nuestra lista interna.
    public List<Funcion> getFunciones() {
        return Collections.unmodifiableList(funciones);
    }

    public Funcion buscarFuncion(int id) throws ReservaException {
        for (int i = 0; i < funciones.size(); i++) {
            if (funciones.get(i).getId() == id) {
                return funciones.get(i);
            }
        }
        throw new ReservaException("No existe la funcion " + id);
    }

    public Reserva reservar(int idFuncion, String cliente, List<String> codigos)
            throws ReservaException {
        if (cliente == null || cliente.trim().isEmpty()) {
            throw new ReservaException("El nombre del cliente es obligatorio.");
        }
        if (codigos.isEmpty()) {
            throw new ReservaException("Debes elegir al menos un asiento.");
        }
        Funcion funcion = buscarFuncion(idFuncion);

        // FASE 1: validar TODO sin modificar nada (así la operación es "todo o nada").
        // LinkedHashSet: detecta repetidos (add devuelve false) y conserva el orden.
        Set<String> pedidos = new LinkedHashSet<String>();
        for (int i = 0; i < codigos.size(); i++) {
            String codigo = Funcion.normalizar(codigos.get(i));
            if (!funcion.asientoValido(codigo)) {
                throw new ReservaException("Asiento inexistente: '" + codigo + "'");
            }
            if (funcion.estaOcupado(codigo)) {
                throw new ReservaException("Asiento ya ocupado: " + codigo);
            }
            if (!pedidos.add(codigo)) {
                throw new ReservaException("Asiento repetido en el pedido: " + codigo);
            }
        }

        // FASE 2: ya sabemos que todo es válido, ahora sí mutamos el estado.
        // for-each: la forma natural de recorrer un Set (no tiene índices).
        for (String codigo : pedidos) {
            funcion.ocupar(codigo);
        }
        String codigoReserva = String.format("R-%04d", siguienteNumeroReserva++);
        Reserva reserva = new Reserva(codigoReserva, funcion, cliente.trim(),
                new ArrayList<String>(pedidos));
        reservas.put(codigoReserva, reserva);
        return reserva;
    }

    public Reserva cancelar(String codigoReserva) throws ReservaException {
        // remove() sobre un Map devuelve el valor eliminado, o null si no existía.
        Reserva reserva = reservas.remove(codigoReserva.trim().toUpperCase());
        if (reserva == null) {
            throw new ReservaException("No existe la reserva " + codigoReserva);
        }
        for (String asiento : reserva.getAsientos()) {
            reserva.getFuncion().liberar(asiento);
        }
        return reserva;
    }

    public List<Reserva> reservasDe(String cliente) {
        List<Reserva> resultado = new ArrayList<Reserva>();
        for (Reserva r : reservas.values()) {
            if (r.getCliente().equalsIgnoreCase(cliente.trim())) {
                resultado.add(r);
            }
        }
        return resultado;
    }
}
