## 1. DESCRIPCIÓN

Gestor de tareas por consola: creas tareas con título y prioridad, las listas, las completas, las eliminas y las buscas. Las tareas se guardan en un archivo de texto (`tareas.txt`), así que sobreviven entre ejecuciones.

Foco: **colecciones + IO**. Uso `List<Tarea>` como cualquier usuario de la API, sin definir clases genéricas propias, y evito a propósito lambdas y streams.

## 2. REQUISITOS FUNCIONALES

- Agregar una tarea (título no vacío + prioridad BAJA/MEDIA/ALTA).
- Listar todas, solo pendientes o solo completadas, ordenadas por prioridad (ALTA primero) y luego por id.
- Marcar una tarea como completada por id.
- Eliminar una tarea por id.
- Buscar tareas por texto (sin distinguir mayúsculas).
- Persistir en archivo en cada cambio y cargar al arrancar. Si el archivo no existe (primera ejecución), se arranca vacío.

## 3. PISTA DE ARQUITECTURA (para adivinar antes de ver el código)

Hay **6 archivos**, cada uno con una única razón para cambiar. Intenta nombrarlos y asignarles responsabilidad con estas preguntas:

- ¿Qué tipo representa un conjunto cerrado de valores (la prioridad)? ¿Por qué no un `String` o un `int`?
- ¿Quién debería saber convertir *una* tarea a una línea de texto y de vuelta? ¿La propia tarea, el que lee el archivo o el menú? ¿Qué pasa con ese formato si el título contiene tu carácter separador?
- ¿Quién abre y cierra archivos? ¿Debería la clase que decide las reglas del negocio (título vacío, id siguiente) importar `java.io`?
- ¿Quién es dueño de la `List<Tarea>`? Si `Main` la manipulara directamente, ¿qué regla se rompería primero?
- ¿Dónde vive el criterio de orden? ¿Hace falta que `Tarea` conozca cómo se ordena?
- ¿Qué debe quedar en `Main`? Pista: nada que no sea leer teclado e imprimir.

Intenta dibujar el diagrama de dependencias (quién conoce a quién) antes de bajar. Si tu diagrama tiene una flecha de `GestorTareas` hacia `java.io`, revísalo.

## 4. CÓDIGO COMPLETO

Estructura: `src/todo/*.java`. Compilar con `javac -d out src/todo/*.java` y ejecutar con `java -cp out todo.Main`.

**Prioridad.java**
```java
package todo;

import java.util.Locale;

public enum Prioridad {
    // OJO: ComparadorPorPrioridad depende de este orden (BAJA < MEDIA < ALTA).
    BAJA, MEDIA, ALTA;

    // Convierte texto del usuario ("alta", " Alta ") a enum. Devuelve null si no es válido.
    // Evito valueOf() + try/catch: una entrada inválida del usuario no es una situación excepcional.
    public static Prioridad desdeTexto(String texto) {
        if (texto == null) {
            return null;
        }
        String limpio = texto.trim().toUpperCase(Locale.ROOT);
        Prioridad[] todas = values();
        for (int i = 0; i < todas.length; i++) {
            if (todas[i].name().equals(limpio)) {
                return todas[i];
            }
        }
        return null;
    }
}
```

**Tarea.java**
```java
package todo;

import java.util.regex.Pattern;

public class Tarea {

    // Formato en disco, una tarea por línea:  id|completada|prioridad|titulo
    private static final String SEPARADOR = "|";
    private static final int CAMPOS = 4;

    private final int id;
    private final String titulo;
    private final Prioridad prioridad;
    private boolean completada; // único estado mutable

    public Tarea(int id, String titulo, Prioridad prioridad, boolean completada) {
        this.id = id;
        this.titulo = titulo;
        this.prioridad = prioridad;
        this.completada = completada;
    }

    public int getId() { return id; }
    public String getTitulo() { return titulo; }
    public Prioridad getPrioridad() { return prioridad; }
    public boolean isCompletada() { return completada; }

    public void marcarCompletada() {
        this.completada = true;
    }

    // Serialización: la tarea sabe cómo escribirse...
    public String aLinea() {
        return id + SEPARADOR + completada + SEPARADOR + prioridad.name() + SEPARADOR + titulo;
    }

    // ...y cómo reconstruirse. Lanza IllegalArgumentException si la línea está corrupta.
    public static Tarea desdeLinea(String linea) {
        // El límite CAMPOS hace que el título (último campo) pueda contener '|' sin romper el parseo.
        // Pattern.quote porque '|' es un metacarácter en regex.
        String[] partes = linea.split(Pattern.quote(SEPARADOR), CAMPOS);
        if (partes.length != CAMPOS) {
            throw new IllegalArgumentException("se esperaban " + CAMPOS + " campos: " + linea);
        }

        int id;
        try {
            id = Integer.parseInt(partes[0]);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("id inválido: " + partes[0]);
        }

        // Estricto a propósito: Boolean.parseBoolean devuelve false para CUALQUIER basura.
        boolean completada;
        if (partes[1].equals("true")) {
            completada = true;
        } else if (partes[1].equals("false")) {
            completada = false;
        } else {
            throw new IllegalArgumentException("estado inválido: " + partes[1]);
        }

        Prioridad prioridad = Prioridad.desdeTexto(partes[2]);
        if (prioridad == null) {
            throw new IllegalArgumentException("prioridad inválida: " + partes[2]);
        }

        return new Tarea(id, partes[3], prioridad, completada);
    }

    @Override
    public String toString() {
        String marca = completada ? "[x]" : "[ ]";
        return marca + " #" + id + " (" + prioridad + ") " + titulo;
    }
}
```

**ComparadorPorPrioridad.java**
```java
package todo;

import java.util.Comparator;

// ALTA primero; a igual prioridad, la más antigua (id menor) primero.
public class ComparadorPorPrioridad implements Comparator<Tarea> {

    @Override
    public int compare(Tarea a, Tarea b) {
        // Orden descendente: invertimos los operandos.
        int porPrioridad = Integer.compare(b.getPrioridad().ordinal(), a.getPrioridad().ordinal());
        if (porPrioridad != 0) {
            return porPrioridad;
        }
        // Desempate determinista. Sin esto el orden entre iguales dependería de la inserción.
        return Integer.compare(a.getId(), b.getId());
    }
}
```

**RepositorioTareas.java** (el único que toca IO)
```java
package todo;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;

public class RepositorioTareas {

    private final Path archivo;

    public RepositorioTareas(String rutaArchivo) {
        this.archivo = Paths.get(rutaArchivo);
    }

    public List<Tarea> cargar() throws IOException {
        List<Tarea> tareas = new ArrayList<>();

        if (!Files.exists(archivo)) {
            return tareas; // primera ejecución: no es un error
        }

        // try-with-resources: el lector se cierra solo, incluso si hay excepción.
        // Charset explícito: sin él dependerías de la configuración de la máquina.
        try (BufferedReader lector = Files.newBufferedReader(archivo, StandardCharsets.UTF_8)) {
            String linea;
            int numeroLinea = 0;
            while ((linea = lector.readLine()) != null) {
                numeroLinea++;
                if (linea.trim().isEmpty()) {
                    continue;
                }
                try {
                    tareas.add(Tarea.desdeLinea(linea));
                } catch (IllegalArgumentException e) {
                    // Limitación conocida: la línea corrupta se omite y, al guardar,
                    // desaparecerá del archivo. Ver "Por qué no se hizo de otra forma".
                    System.err.println("Línea " + numeroLinea + " ignorada: " + e.getMessage());
                }
            }
        }
        return tareas;
    }

    public void guardar(List<Tarea> tareas) throws IOException {
        // Escribimos a un temporal y luego renombramos. Si el programa muere a mitad de
        // escritura, tareas.txt sigue intacto (escribir directo lo dejaría truncado).
        Path temporal = Paths.get(archivo.toString() + ".tmp");

        try (BufferedWriter escritor = Files.newBufferedWriter(temporal, StandardCharsets.UTF_8)) {
            for (int i = 0; i < tareas.size(); i++) {
                escritor.write(tareas.get(i).aLinea());
                escritor.newLine(); // separador de línea correcto según el SO
            }
        }

        Files.move(temporal, archivo, StandardCopyOption.ATOMIC_MOVE);
    }
}
```

**GestorTareas.java** (reglas de negocio, cero IO)
```java
package todo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class GestorTareas {

    public enum Filtro { TODAS, PENDIENTES, COMPLETADAS }

    private final List<Tarea> tareas;
    private int siguienteId;

    public GestorTareas(List<Tarea> iniciales) {
        // Copia defensiva: no compartimos la lista con quien nos la pasó.
        this.tareas = new ArrayList<>(iniciales);
        this.siguienteId = calcularSiguienteId();
    }

    // El id sale del máximo existente + 1 (no de tareas.size()+1: al borrar se repetirían ids).
    private int calcularSiguienteId() {
        int max = 0;
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() > max) {
                max = tareas.get(i).getId();
            }
        }
        return max + 1;
    }

    public Tarea agregar(String titulo, Prioridad prioridad) {
        if (titulo == null || titulo.trim().isEmpty()) {
            throw new IllegalArgumentException("El título no puede estar vacío");
        }
        Tarea nueva = new Tarea(siguienteId, titulo.trim(), prioridad, false);
        siguienteId++;
        tareas.add(nueva);
        return nueva;
    }

    public boolean completar(int id) {
        Tarea tarea = buscarPorId(id);
        if (tarea == null) {
            return false;
        }
        tarea.marcarCompletada();
        return true;
    }

    public boolean eliminar(int id) {
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() == id) {
                // 'i' es int primitivo => remove(int index). Si fuera Integer, llamaría
                // a remove(Object) y buscaría por equals(). Trampa clásica de List.
                tareas.remove(i);
                return true;
            }
        }
        return false;
    }

    public List<Tarea> listar(Filtro filtro) {
        List<Tarea> resultado = new ArrayList<>();
        for (int i = 0; i < tareas.size(); i++) {
            Tarea t = tareas.get(i);
            boolean incluir;
            switch (filtro) {
                case PENDIENTES:
                    incluir = !t.isCompletada();
                    break;
                case COMPLETADAS:
                    incluir = t.isCompletada();
                    break;
                default:
                    incluir = true;
                    break;
            }
            if (incluir) {
                resultado.add(t);
            }
        }
        // Ordenamos la copia, nunca la lista interna: así el orden de creación se conserva.
        Collections.sort(resultado, new ComparadorPorPrioridad());
        return resultado;
    }

    public List<Tarea> buscar(String texto) {
        List<Tarea> resultado = new ArrayList<>();
        String aguja = texto.trim().toLowerCase();
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getTitulo().toLowerCase().contains(aguja)) {
                resultado.add(tareas.get(i));
            }
        }
        return resultado;
    }

    // Para persistir: copia en orden de creación (el repositorio no necesita acceso a la lista interna).
    public List<Tarea> todasEnOrdenDeCreacion() {
        return new ArrayList<>(tareas);
    }

    private Tarea buscarPorId(int id) {
        for (int i = 0; i < tareas.size(); i++) {
            if (tareas.get(i).getId() == id) {
                return tareas.get(i);
            }
        }
        return null;
    }
}
```

**Main.java** (solo teclado y pantalla)
```java
package todo;

import java.io.IOException;
import java.util.List;
import java.util.Scanner;

public class Main {

    private static final String ARCHIVO = "tareas.txt";

    public static void main(String[] args) {
        RepositorioTareas repo = new RepositorioTareas(ARCHIVO);

        GestorTareas gestor;
        try {
            gestor = new GestorTareas(repo.cargar());
        } catch (IOException e) {
            // Si no podemos leer, no arrancamos: seguir y luego guardar pisaría datos existentes.
            System.err.println("No se pudo leer " + ARCHIVO + ": " + e.getMessage());
            return;
        }

        Scanner teclado = new Scanner(System.in);
        boolean salir = false;

        while (!salir && teclado.hasNextLine()) { // hasNextLine: tolera Ctrl+D sin explotar
            mostrarMenu();
            String opcion = teclado.nextLine().trim();

            switch (opcion) {
                case "1":
                    accionAgregar(teclado, gestor, repo);
                    break;
                case "2":
                    imprimir(gestor.listar(GestorTareas.Filtro.TODAS));
                    break;
                case "3":
                    imprimir(gestor.listar(GestorTareas.Filtro.PENDIENTES));
                    break;
                case "4":
                    imprimir(gestor.listar(GestorTareas.Filtro.COMPLETADAS));
                    break;
                case "5":
                    accionCompletar(teclado, gestor, repo);
                    break;
                case "6":
                    accionEliminar(teclado, gestor, repo);
                    break;
                case "7":
                    System.out.print("Texto a buscar: ");
                    imprimir(gestor.buscar(teclado.nextLine()));
                    break;
                case "0":
                    salir = true;
                    break;
                default:
                    System.out.println("Opción no válida.");
                    break;
            }
        }
        System.out.println("¡Hasta luego!");
    }

    private static void mostrarMenu() {
        System.out.println();
        System.out.println("=== TODO ===");
        System.out.println("1) Agregar        2) Listar todas");
        System.out.println("3) Pendientes     4) Completadas");
        System.out.println("5) Completar      6) Eliminar");
        System.out.println("7) Buscar         0) Salir");
        System.out.print("> ");
    }

    private static void accionAgregar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        System.out.print("Título: ");
        String titulo = teclado.nextLine();
        System.out.print("Prioridad (BAJA/MEDIA/ALTA): ");
        Prioridad prioridad = Prioridad.desdeTexto(teclado.nextLine());

        if (prioridad == null) {
            System.out.println("Prioridad inválida.");
            return;
        }
        try {
            Tarea creada = gestor.agregar(titulo, prioridad);
            guardar(repo, gestor);
            System.out.println("Creada: " + creada);
        } catch (IllegalArgumentException e) {
            System.out.println("Error: " + e.getMessage());
        }
    }

    private static void accionCompletar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        int id = leerId(teclado);
        if (id == -1) {
            return;
        }
        if (gestor.completar(id)) {
            guardar(repo, gestor);
            System.out.println("Tarea #" + id + " completada.");
        } else {
            System.out.println("No existe la tarea #" + id);
        }
    }

    private static void accionEliminar(Scanner teclado, GestorTareas gestor, RepositorioTareas repo) {
        int id = leerId(teclado);
        if (id == -1) {
            return;
        }
        if (gestor.eliminar(id)) {
            guardar(repo, gestor);
            System.out.println("Tarea #" + id + " eliminada.");
        } else {
            System.out.println("No existe la tarea #" + id);
        }
    }

    // Devuelve -1 si la entrada no es válida (los ids reales empiezan en 1, así que no choca).
    // Leemos con nextLine() + parseInt, no nextInt(): nextInt deja el '\n' pendiente en el buffer.
    private static int leerId(Scanner teclado) {
        System.out.print("ID: ");
        try {
            return Integer.parseInt(teclado.nextLine().trim());
        } catch (NumberFormatException e) {
            System.out.println("ID inválido.");
            return -1;
        }
    }

    // Guardamos tras CADA cambio: si el programa muere, no se pierde nada.
    private static void guardar(RepositorioTareas repo, GestorTareas gestor) {
        try {
            repo.guardar(gestor.todasEnOrdenDeCreacion());
        } catch (IOException e) {
            System.out.println("ADVERTENCIA: no se pudo guardar: " + e.getMessage());
        }
    }

    private static void imprimir(List<Tarea> lista) {
        if (lista.isEmpty()) {
            System.out.println("(sin resultados)");
            return;
        }
        for (int i = 0; i < lista.size(); i++) {
            System.out.println(lista.get(i));
        }
    }
}
```

**Debilidades que conviene que veas:** el formato de texto es frágil, porque cualquier edición manual puede corromper una línea. Si hay una corrupta, se omite y el siguiente guardado la borra del archivo. Para un proyecto de práctica es aceptable, pero en producción fallarías al cargar o moverías las líneas rotas a un archivo aparte.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**`Map<Integer, Tarea>` en lugar de `List<Tarea>`.** Es la alternativa tentadora, porque buscar/completar/eliminar por id pasaría de O(n) a O(1). Descartada porque:
- Con decenas o cientos de tareas la diferencia es irrelevante.
- La lista da gratis el orden de creación, que necesitamos para persistir de forma estable. Con `HashMap` tendrías que reordenar; con `LinkedHashMap` funcionaría, pero añade complejidad sin beneficio medible aquí.
- Recorrer la lista con bucles es justo la práctica de colecciones que busca el ejercicio.

**Serialización binaria (`Serializable` + `ObjectOutputStream`) en lugar de texto delimitado.** Escribirías dos líneas y listo. Descartada porque:
- El archivo no es legible ni editable, y es opaco para depurar.
- Cualquier cambio en la clase `Tarea` (agregar un campo) puede romper la compatibilidad con archivos antiguos.
- No practicas parseo, validación ni manejo de líneas corruptas, que es justo lo que enseña el IO real.
- Deserializar datos no confiables es una vulnerabilidad conocida.

## 6. EXTENSIÓN SUGERIDA (sin implementarla)

**Fecha límite opcional por tarea, con un comando "vencidas".** Antes de tocar nada, piensa:

- ¿Qué cambia en el formato de línea? ¿Dónde pondrías el campo nuevo para no romper el parseo del título?
- Tu `tareas.txt` actual tiene líneas de 4 campos. ¿Cómo cargarías esas líneas antiguas con la versión nueva, y qué dice eso sobre versionar un formato de archivo?
- ¿Qué clases cambian y cuáles no deberían enterarse? Si tu respuesta incluye `Main` para la lógica de "vencida", revisa la responsabilidad.
- ¿Qué pasa con el comparador? ¿Una tarea vencida debería subir en el listado?
