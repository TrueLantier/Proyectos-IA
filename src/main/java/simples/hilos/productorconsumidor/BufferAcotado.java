package simples.hilos.productorconsumidor;

import javax.swing.plaf.TableHeaderUI;

/**
 * Buffer circular de capacidad fija. Es el "monitor": todo el estado
 * compartido vive aqui y solo se toca dentro de metodos synchronized.
 */
public class BufferAcotado {

    // Mensaje especial ("poison pill") que indica "no hay mas trabajo".
    public static final String FIN = "__FIN__";

    private final String[] datos;
    private int cabeza = 0;   // indice del proximo elemento a LEER
    private int cola = 0;     // indice de la proxima posicion a ESCRIBIR
    private int cantidad = 0; // elementos actualmente en el buffer

    public BufferAcotado(int capacidad) {
        if (capacidad <= 0) {
            throw new IllegalArgumentException("La capacidad debe ser > 0");
        }
        this.datos = new String[capacidad];
    }

    // Poner en los métodos sincronizados el println.

    public synchronized void poner(String item) throws InterruptedException {
        // while, NO if: al despertar hay que re-verificar la condicion.
        // Otro hilo pudo llenar el buffer antes de que nosotros obtengamos el lock.
        while (cantidad == datos.length) {
            wait(); // libera el lock y duerme hasta que alguien llame notify
        }
        datos[cola] = item;
        cola = (cola + 1) % datos.length; // circular: vuelve a 0 al llegar al final
        cantidad++;
        System.out.println("[+] " + Thread.currentThread().getName() + " produjo " + item);
        notifyAll(); // despierta a todos; los consumidores dormidos podran avanzar
    }

    public synchronized String tomar() throws InterruptedException {
        while (cantidad == 0) {
            wait();
        }
        String item = datos[cabeza];
        datos[cabeza] = null; // ayuda al GC y facilita depurar
        cabeza = (cabeza + 1) % datos.length;
        cantidad--;
        System.out.println("    [-] " + Thread.currentThread().getName() + " proceso " + item);
        notifyAll(); // despierta a los productores dormidos
        return item;
    }

    public synchronized int getCantidad() {
        return cantidad;
    }
}
