package simples.hilos.bancocontransferencias;

/**
 * Agrupa las cuentas y ofrece la operacion de transferencia.
 * Se usa un array simple porque el numero de cuentas es fijo.
 */
public class Banco {

    private final CuentaBancaria[] cuentas;

    public Banco(int numeroCuentas, long saldoInicialPorCuenta) {
        cuentas = new CuentaBancaria[numeroCuentas];
        for (int i = 0; i < cuentas.length; i++) {
            cuentas[i] = new CuentaBancaria(i, saldoInicialPorCuenta);
        }
    }

    public int getNumeroCuentas() {
        return cuentas.length;
    }

    /**
     * Transfiere 'monto' centavos de una cuenta a otra, de forma atomica.
     *
     * @return true si se realizo; false si el origen no tenia fondos.
     * @throws IllegalArgumentException si los parametros son invalidos.
     */
    public boolean transferir(int idOrigen, int idDestino, long monto) {
        if (monto <= 0) {
            throw new IllegalArgumentException("El monto debe ser positivo");
        }
        if (idOrigen == idDestino) {
            throw new IllegalArgumentException("Origen y destino son la misma cuenta");
        }
        if (idOrigen < 0 || idOrigen >= cuentas.length
                || idDestino < 0 || idDestino >= cuentas.length) {
            throw new IllegalArgumentException("Cuenta inexistente");
        }

        CuentaBancaria origen = cuentas[idOrigen];
        CuentaBancaria destino = cuentas[idDestino];

        // CLAVE ANTI-DEADLOCK: siempre bloqueamos primero la cuenta de menor id,
        // sin importar cual sea origen o destino. Asi, dos hilos que hacen
        // A->B y B->A piden los locks en el MISMO orden y nunca se esperan en circulo.
        CuentaBancaria primera;
        CuentaBancaria segunda;
        if (origen.getId() < destino.getId()) {
            primera = origen;
            segunda = destino;
        } else {
            primera = destino;
            segunda = origen;
        }

        // Mantenemos AMBOS locks durante toda la operacion: ningun otro hilo
        // puede ver (ni modificar) estas cuentas en un estado intermedio.
        // Los metodos de CuentaBancaria tambien son synchronized, pero como el
        // monitor es reentrante, el mismo hilo los vuelve a adquirir sin problema.
        synchronized (primera) {
            synchronized (segunda) {
                if (!origen.retirar(monto)) {
                    return false;   // sin fondos: no se modifico nada
                }
                destino.depositar(monto);
                return true;
            }
        }
    }

    /**
     * Suma de todos los saldos. Solo es fiable si no hay transferencias en curso
     * (por ejemplo, despues de hacer join() a todos los hilos).
     */
    public long saldoTotal() {
        long total = 0;
        for (int i = 0; i < cuentas.length; i++) {
            total += cuentas[i].getSaldo();
        }
        return total;
    }
}
