Asumo este foco: **colecciones (`List`, `Set`, `Map`) + POO básica + excepciones + E/S por consola**. Dejo fuera hilos, persistencia en archivos, lambdas/streams y generics propios. Las colecciones usan `<String>` porque Java lo exige, pero no hay que diseñar nada genérico.

---

## 1. DESCRIPCIÓN

Aplicación de consola para un cine pequeño. Permite ver funciones, mostrar el mapa de asientos de una sala, reservar varios asientos a la vez, cancelar reservas y consultar las reservas de un cliente. Todo vive en memoria mientras el programa corre.

## 2. REQUISITOS FUNCIONALES

- Listar funciones (película, horario, precio).
- Mostrar el mapa de una sala (`.` libre, `X` ocupado).
- Reservar uno o varios asientos (`A1,A2,B3`) para un cliente.
- La reserva es **atómica**: si un asiento falla, no se reserva ninguno.
- Rechazar asientos inexistentes, ocupados o repetidos en el mismo pedido.
- Cancelar una reserva por código (`R-0001`) liberando sus asientos.
- Listar las reservas de un cliente.
- Dinero como `int` (sin `double`).

## 3. PISTA DE ARQUITECTURA (sin código)

Son **8 archivos**: 1 `enum`, 4 clases de dominio, 1 excepción propia, 1 clase de "servicio" y 1 `Main`. Intenta adivinar nombres y relaciones con estas preguntas:

- ¿Qué clase **es dueña** de saber qué asientos están ocupados: la reserva, la función o el cine? ¿Por qué?
- ¿Qué colección usarías para los asientos ocupados si solo necesitas preguntar "¿está este código?" rápidamente y sin duplicados?
- ¿Cómo encontrarías una reserva por su código en O(1)? ¿Qué colección, y por qué no una lista?
- ¿Quién genera los códigos `R-0001`: la reserva o quien las administra?
- ¿Qué clase debe **ignorar por completo** que existe `Scanner` y `System.out` (salvo para mostrar texto)? Esa frontera es lo más importante del diseño.
- Para "todo o nada" al reservar: ¿qué dos fases necesitas?

Intenta dibujar el diagrama de clases antes de seguir.

## 4. CÓDIGO COMPLETO

Compila con `javac *.java` y ejecuta con `java Main` (Java 8+).

**Clasificacion.java**
```java
// Enum: conjunto cerrado de valores. Evita "magic strings" como "+12".
public enum Clasificacion {
    TODOS, MAYORES_12, MAYORES_18
}
```

**ReservaException.java**
```java
// Excepción propia (checked): obliga al llamador a decidir qué hacer ante
// un error de negocio (asiento ocupado, reserva inexistente, etc.).
public class ReservaException extends Exception {
    public ReservaException(String mensaje) {
        super(mensaje);
    }
}
```

**Pelicula.java**
```java
// Clase inmutable: todos los campos son final y no hay setters.
public class Pelicula {
    private final String titulo;
    private final int duracionMin;
    private final Clasificacion clasificacion;

    public Pelicula(String titulo, int duracionMin, Clasificacion clasificacion) {
        this.titulo = titulo;
        this.duracionMin = duracionMin;
        this.clasificacion = clasificacion;
    }

    public String getTitulo() { return titulo; }

    @Override
    public String toString() {
        return titulo + " (" + duracionMin + " min, " + clasificacion + ")";
    }
}
```

**Funcion.java**
```java
import java.util.HashSet;
import java.util.Set;

// Una proyección concreta: película + horario + sala. Es la DUEÑA del estado
// de ocupación de sus asientos, así que la regla "no hay doble reserva" vive aquí.
public class Funcion {
    private final int id;
    private final Pelicula pelicula;
    private final String horario;
    private final int filas;      // filas A, B, C...
    private final int columnas;   // asientos 1..columnas
    private final int precio;     // por asiento, en entero (nada de double para dinero)

    // Set: sin duplicados y contains() en O(1). Guardamos códigos como "B7".
    private final Set<String> ocupados = new HashSet<String>();

    public Funcion(int id, Pelicula pelicula, String horario,
                   int filas, int columnas, int precio) {
        this.id = id;
        this.pelicula = pelicula;
        this.horario = horario;
        this.filas = filas;
        this.columnas = columnas;
        this.precio = precio;
    }

    // Normaliza la entrada del usuario: " b7 " -> "B7"
    public static String normalizar(String codigo) {
        return codigo == null ? "" : codigo.trim().toUpperCase();
    }

    // ¿El código existe en esta sala? (formato letra + número dentro de rango)
    public boolean asientoValido(String codigo) {
        if (codigo.length() < 2) {
            return false;
        }
        char fila = codigo.charAt(0);
        if (fila < 'A' || fila >= 'A' + filas) {
            return false;
        }
        int numero;
        try {
            numero = Integer.parseInt(codigo.substring(1));
        } catch (NumberFormatException e) {
            return false;
        }
        return numero >= 1 && numero <= columnas;
    }

    public boolean estaOcupado(String codigo) {
        return ocupados.contains(codigo);
    }

    // Sin "public": solo el código del mismo paquete (Cine) puede mutar la ocupación.
    // (En un proyecto real usarías un paquete propio para que esto tenga efecto.)
    void ocupar(String codigo) { ocupados.add(codigo); }
    void liberar(String codigo) { ocupados.remove(codigo); }

    // Dibuja la sala. Devuelve String (no imprime): la vista decide qué hacer con él.
    public String mapaDeSala() {
        StringBuilder sb = new StringBuilder();
        sb.append("     ");
        for (int c = 1; c <= columnas; c++) {
            sb.append(String.format("%3d", c));
        }
        sb.append("\n");
        for (int f = 0; f < filas; f++) {
            char letra = (char) ('A' + f);
            sb.append("  ").append(letra).append("  ");
            for (int c = 1; c <= columnas; c++) {
                String codigo = "" + letra + c;
                sb.append(ocupados.contains(codigo) ? "  X" : "  .");
            }
            sb.append("\n");
        }
        return sb.toString();
    }

    public int getId() { return id; }
    public int getPrecio() { return precio; }
    public Pelicula getPelicula() { return pelicula; }
    public String getHorario() { return horario; }

    @Override
    public String toString() {
        return "[" + id + "] " + pelicula + " - " + horario + " - $" + precio;
    }
}
```

**Reserva.java**
```java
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
```

**Cine.java**
```java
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
```

**Main.java**
```java
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

// Capa de presentación: SOLO lee/imprime y delega todo en Cine.
public class Main {
    private static final Scanner in = new Scanner(System.in);
    private static final Cine cine = new Cine();

    public static void main(String[] args) {
        precargarDatos();
        int opcion = -1;
        while (opcion != 0) {
            mostrarMenu();
            opcion = leerEntero("Opcion: ");
            try {
                switch (opcion) {
                    case 1: listarFunciones(); break;
                    case 2: verSala(); break;
                    case 3: reservar(); break;
                    case 4: cancelar(); break;
                    case 5: misReservas(); break;
                    case 0: System.out.println("Hasta luego."); break;
                    default: System.out.println("Opcion invalida.");
                }
            } catch (ReservaException e) {
                // Único punto donde se traducen errores de negocio a mensajes de usuario.
                System.out.println("[!] " + e.getMessage());
            }
        }
    }

    private static void precargarDatos() {
        cine.crearFuncion(new Pelicula("Interestelar", 169, Clasificacion.MAYORES_12),
                "18:30", 5, 8, 10);
        cine.crearFuncion(new Pelicula("Coco", 105, Clasificacion.TODOS),
                "16:00", 4, 6, 7);
    }

    private static void mostrarMenu() {
        System.out.println("\n=== CINE ===");
        System.out.println("1. Ver funciones");
        System.out.println("2. Ver sala");
        System.out.println("3. Reservar");
        System.out.println("4. Cancelar reserva");
        System.out.println("5. Mis reservas");
        System.out.println("0. Salir");
    }

    private static void listarFunciones() {
        List<Funcion> funciones = cine.getFunciones();
        for (int i = 0; i < funciones.size(); i++) {
            System.out.println(funciones.get(i));
        }
    }

    private static void verSala() throws ReservaException {
        int id = leerEntero("ID de funcion: ");
        System.out.println(cine.buscarFuncion(id).mapaDeSala());
    }

    private static void reservar() throws ReservaException {
        listarFunciones();
        int id = leerEntero("ID de funcion: ");
        System.out.println(cine.buscarFuncion(id).mapaDeSala());
        System.out.print("Nombre del cliente: ");
        String cliente = in.nextLine();
        System.out.print("Asientos (ej: A1,A2,B3): ");
        String[] partes = in.nextLine().split(",");
        List<String> codigos = new ArrayList<String>();
        for (int i = 0; i < partes.length; i++) {
            codigos.add(partes[i]);
        }
        Reserva r = cine.reservar(id, cliente, codigos);
        System.out.println("Reserva creada: " + r);
    }

    private static void cancelar() throws ReservaException {
        System.out.print("Codigo de reserva: ");
        Reserva r = cine.cancelar(in.nextLine());
        System.out.println("Cancelada: " + r);
    }

    private static void misReservas() {
        System.out.print("Nombre del cliente: ");
        List<Reserva> lista = cine.reservasDe(in.nextLine());
        if (lista.isEmpty()) {
            System.out.println("Sin reservas.");
        }
        for (int i = 0; i < lista.size(); i++) {
            System.out.println(lista.get(i));
        }
    }

    // Lee una línea y la convierte a int; repite hasta que sea válida.
    // Se usa nextLine() siempre: mezclar nextInt() con nextLine() deja saltos de línea colgados.
    private static int leerEntero(String mensaje) {
        while (true) {
            System.out.print(mensaje);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Escribe un numero entero.");
            }
        }
    }
}
```

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

1. **`boolean[][]` para la sala en vez de `Set<String>`.** La matriz es natural para *dibujar* y no es una mala opción. La descarté porque aquí el foco son las colecciones y el `Set` da `contains` directo, deduplicación y cero conversión código↔índices. El coste es que dibujar el mapa requiere reconstruir cada código dentro del bucle, y para un cine real con tipos de asiento probablemente evolucionarías a una clase `Asiento`.

2. **Excepciones en vez de devolver `boolean`/`null`.** Con `boolean reservar(...)` solo sabrías *que* falló, no *por qué* (inexistente, ocupado, repetido). Con `null` te expones a `NullPointerException` más adelante. La excepción *checked* obliga además a manejar el error en la capa correcta (`Main`). El precio es algo más de ceremonia, y para errores de programador (no de negocio) usarías `IllegalArgumentException`.

## 6. EXTENSIÓN SUGERIDA

**Tarifas por tipo de asiento**: las dos últimas filas son VIP (más caras) y existe un descuento de estudiante.

Antes de tocar código, piensa:
- ¿Dónde guardarías el "tipo" de un asiento si hoy solo existen códigos `String` en un `Set`? ¿Sigue siendo la mejor estructura?
- ¿`getTotal()` seguiría viviendo en `Reserva`, o el cálculo pasa a otra clase? ¿Qué pasa si la tarifa cambia *después* de reservar?
- ¿Un `enum` con precio incluido te sirve, o necesitas algo más flexible?

Si quieres, te paso este proyecto empaquetado en archivos `.java` listos para descargar.
