package simples.hilos.simuladordecajeros;

import java.util.LinkedList;
import java.util.Queue;

/**
 * Monitor: encapsula la cola y TODA la sincronizacion.
 * Ni el generador ni los cajeros usan synchronized/wait/notify directamente;
 * solo llaman a estos metodos. Asi la logica delicada vive en un solo lugar.
 */
public class ColaClientes {

    // Declaramos con la interfaz (Queue) y no con la clase concreta.
    private final Queue<Cliente> clientes = new LinkedList<Cliente>();

    // Sin volatile: este flag solo se lee y escribe dentro de metodos
    // synchronized, y eso ya garantiza visibilidad entre hilos.
    private boolean cerrada = false;

    /** Lo llama el generador. Encola y despierta a los cajeros dormidos. */
    public synchronized void agregar(Cliente cliente) {
        if (cerrada) {
            throw new IllegalStateException("La cola ya esta cerrada");
        }
        // System.out.println(Thread.currentThread().getName() + " generó un cliente");
        clientes.offer(cliente);
        notifyAll(); // puede haber varios cajeros esperando
    }

    /**
     * Lo llaman los cajeros. Bloquea mientras no haya nadie y la cola siga abierta.
     * Devuelve null cuando la cola esta cerrada Y vacia: senal de "ya puedes irte".
     */
    public synchronized Cliente tomar() throws InterruptedException {
        // while y no if: al despertar hay que RE-comprobar la condicion,
        // porque otro cajero pudo haberse llevado al cliente primero.
        while (clientes.isEmpty() && !cerrada) {
            wait();
        }
        // System.out.println(Thread.currentThread().getName() + " recibió un cliente");
        return clientes.poll(); // null si esta vacia (caso: cerrada y vacia)
    }

    /** Lo llama el generador al terminar. Despierta a todos para que vean el cierre. */
    public synchronized void cerrar() {
        cerrada = true;
        notifyAll();
    }
}
