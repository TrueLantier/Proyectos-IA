package simples.hilos.bancocontransferencias;

/**
 * Una cuenta con id fijo y saldo mutable.
 * Los metodos que tocan el saldo son synchronized: asi cada cuenta es
 * segura por si sola Y se garantiza la visibilidad de los cambios entre hilos
 * (sin volatile, la lectura/escritura bajo el mismo monitor ya lo asegura).
 */
public class CuentaBancaria {

    private final int id;       // final: nunca cambia, se puede leer sin lock
    private long saldo;         // en centavos; SOLO se accede dentro de synchronized

    public CuentaBancaria(int id, long saldoInicial) {
        this.id = id;
        this.saldo = saldoInicial;
    }

    public int getId() {
        return id;
    }

    public synchronized long getSaldo() {
        return saldo;
    }

    /** Resta si hay fondos suficientes. Devuelve true si pudo. */
    public synchronized boolean retirar(long monto) {
        if (saldo < monto) {
            return false;
        }
        saldo -= monto;
        return true;
    }

    public synchronized void depositar(long monto) {
        saldo += monto;
    }
}
