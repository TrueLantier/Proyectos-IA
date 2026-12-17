# Mini proyecto: Gestor de contactos en memoria

**Conceptos a practicar:** `HashMap`, `ArrayList`, `Comparable` + `Collections.sort`, `Optional`, iteración con for-each, y entrada/salida por consola con `Scanner`. Sin persistencia en archivos y sin lambdas ni streams.

---

## 1. DESCRIPCIÓN

Aplicación de consola con menú que permite crear, listar, buscar, actualizar y borrar contactos. Todo vive en memoria dentro de un `HashMap<Integer, Contact>`, así que al cerrar el programa los datos se pierden. El objetivo es entender bien qué hace cada operación del mapa y dónde empieza a sufrir.

## 2. REQUISITOS FUNCIONALES

- Añadir contacto (nombre, teléfono, email opcional) con ID autogenerado.
- Listar todos los contactos ordenados alfabéticamente por nombre.
- Buscar por ID (exacto) y por nombre (coincidencia parcial, sin distinguir mayúsculas).
- Actualizar un contacto (Enter vacío = mantener el valor actual).
- Eliminar por ID.
- Reglas: nombre y teléfono obligatorios, y no puede haber dos contactos con el mismo teléfono.
- La entrada inválida (un "abc" donde va un número) no debe romper el programa.

## 3. PISTA DE ARQUITECTURA (intenta adivinar antes de seguir)

Son **3 clases**, y cada una tiene una única razón para cambiar. Antes de bajar, intenta responder:

1. ¿Qué objeto representa los *datos* de una persona? ¿Qué campos deben poder cambiar después de creado y cuáles no jamás?
2. ¿Quién debería ser dueño del `HashMap` y de las reglas ("teléfono duplicado", "nombre vacío")? ¿Debería esa clase llamar a `System.out.println`? ¿Por qué sí o por qué no?
3. ¿Quién habla con el usuario (menú, `Scanner`, mensajes)? Si mañana quisieras cambiar la consola por una interfaz Swing, ¿qué clase tendrías que tocar y cuáles no?
4. ¿Qué usarías como *clave* del mapa: nombre, teléfono o algo más? Piensa qué pasa cuando el usuario edita ese dato.

Cuando tengas tu boceto, compáralo con la solución.

## 4. CÓDIGO COMPLETO

### `Contact.java`

```java
/**
 * Modelo de datos. Solo guarda información, no tiene lógica de negocio.
 * Implementa Comparable para que Collections.sort() sepa ordenar contactos
 * sin necesidad de pasarle un Comparator aparte.
 */
public class Contact implements Comparable<Contact> {

    private final int id;       // final: el ID nunca cambia una vez asignado
    private String name;
    private String phone;
    private String email;

    public Contact(int id, String name, String phone, String email) {
        this.id = id;
        this.name = name;
        this.phone = phone;
        this.email = email;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }

    public void setName(String name) { this.name = name; }
    public void setPhone(String phone) { this.phone = phone; }
    public void setEmail(String email) { this.email = email; }

    /** Orden natural: alfabético por nombre, ignorando mayusculas. */
    @Override
    public int compareTo(Contact other) {
        return this.name.compareToIgnoreCase(other.name);
    }

    @Override
    public String toString() {
        String emailText = email.isEmpty() ? "(sin email)" : email;
        return "[" + id + "] " + name + " | " + phone + " | " + emailText;
    }
}
```

### `ContactBook.java`

```java
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Logica de negocio + almacenamiento en memoria.
 * No imprime nada ni lee del teclado: solo recibe datos, valida,
 * y devuelve resultados o lanza excepciones.
 */
public class ContactBook {

    // Programamos contra la interfaz Map, la implementacion es HashMap.
    private final Map<Integer, Contact> contacts = new HashMap<>();
    private int nextId = 1;

    /** CREATE. Lanza IllegalArgumentException si los datos no son validos. */
    public Contact add(String name, String phone, String email) {
        validate(name, phone, -1); // -1: ningun contacto existente tiene ese ID
        Contact contact = new Contact(nextId, name.trim(), phone.trim(), email.trim());
        contacts.put(nextId, contact);
        nextId++;
        return contact;
    }

    /** READ por clave: O(1) en promedio. */
    public Optional<Contact> findById(int id) {
        // ofNullable: get() devuelve null si la clave no existe
        return Optional.ofNullable(contacts.get(id));
    }

    /** READ por nombre: recorre todos los valores, O(n). */
    public List<Contact> searchByName(String text) {
        String needle = text.trim().toLowerCase();
        List<Contact> result = new ArrayList<>();
        for (Contact c : contacts.values()) {
            if (c.getName().toLowerCase().contains(needle)) {
                result.add(c);
            }
        }
        Collections.sort(result); // usa Contact.compareTo
        return result;
    }

    /** READ de todos. HashMap NO garantiza orden, asi que ordenamos una copia. */
    public List<Contact> listAll() {
        List<Contact> list = new ArrayList<>(contacts.values());
        Collections.sort(list);
        return list;
    }

    /** UPDATE. Devuelve false si el ID no existe. */
    public boolean update(int id, String name, String phone, String email) {
        Contact contact = contacts.get(id);
        if (contact == null) {
            return false;
        }
        // Validamos ANTES de modificar: si falla, el contacto queda intacto.
        validate(name, phone, id);
        contact.setName(name.trim());
        contact.setPhone(phone.trim());
        contact.setEmail(email.trim());
        return true; // no hace falta put(): modificamos el mismo objeto
    }

    /** DELETE. remove() devuelve el valor eliminado, o null si no existia. */
    public boolean delete(int id) {
        return contacts.remove(id) != null;
    }

    public int size() {
        return contacts.size();
    }

    /**
     * Reglas de negocio. ignoreId permite que un contacto "choque consigo
     * mismo" al actualizarse (su propio telefono no cuenta como duplicado).
     */
    private void validate(String name, String phone, int ignoreId) {
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("El nombre es obligatorio.");
        }
        if (phone == null || phone.trim().isEmpty()) {
            throw new IllegalArgumentException("El telefono es obligatorio.");
        }
        for (Contact other : contacts.values()) {
            if (other.getId() != ignoreId && other.getPhone().equals(phone.trim())) {
                throw new IllegalArgumentException(
                        "Ya existe un contacto con ese telefono: " + other.getName());
            }
        }
    }
}
```

### `Main.java`

```java
import java.util.List;
import java.util.Optional;
import java.util.Scanner;

/**
 * Capa de presentacion: menu, lectura de teclado y mensajes.
 * Toda la logica vive en ContactBook.
 */
public class Main {

    private static final Scanner in = new Scanner(System.in);
    private static final ContactBook book = new ContactBook();

    public static void main(String[] args) {
        boolean running = true;
        while (running) {
            printMenu();
            String option = in.nextLine().trim();
            try {
                switch (option) {
                    case "1": addContact();    break;
                    case "2": listContacts();  break;
                    case "3": findContact();   break;
                    case "4": searchContacts(); break;
                    case "5": updateContact(); break;
                    case "6": deleteContact(); break;
                    case "0": running = false; break;
                    default:  System.out.println("Opcion no valida.");
                }
            } catch (IllegalArgumentException e) {
                // Errores de validacion lanzados por ContactBook
                System.out.println("Error: " + e.getMessage());
            }
        }
        System.out.println("Hasta luego.");
    }

    private static void printMenu() {
        System.out.println("\n=== GESTOR DE CONTACTOS (" + book.size() + ") ===");
        System.out.println("1. Anadir");
        System.out.println("2. Listar todos");
        System.out.println("3. Buscar por ID");
        System.out.println("4. Buscar por nombre");
        System.out.println("5. Actualizar");
        System.out.println("6. Eliminar");
        System.out.println("0. Salir");
        System.out.print("Opcion: ");
    }

    private static void addContact() {
        String name = readLine("Nombre: ");
        String phone = readLine("Telefono: ");
        String email = readLine("Email (opcional): ");
        Contact created = book.add(name, phone, email);
        System.out.println("Creado: " + created);
    }

    private static void listContacts() {
        printList(book.listAll());
    }

    private static void findContact() {
        int id = readInt("ID: ");
        Optional<Contact> found = book.findById(id);
        if (found.isPresent()) {
            System.out.println(found.get());
        } else {
            System.out.println("No existe un contacto con ID " + id);
        }
    }

    private static void searchContacts() {
        printList(book.searchByName(readLine("Texto a buscar: ")));
    }

    private static void updateContact() {
        int id = readInt("ID a actualizar: ");
        Optional<Contact> found = book.findById(id);
        if (!found.isPresent()) {
            System.out.println("No existe un contacto con ID " + id);
            return;
        }
        Contact current = found.get();
        System.out.println("Actual: " + current + "  (Enter = mantener)");

        String name = readLine("Nuevo nombre: ");
        String phone = readLine("Nuevo telefono: ");
        String email = readLine("Nuevo email: ");

        // Enter vacio => conservamos el valor actual
        if (name.trim().isEmpty())  name = current.getName();
        if (phone.trim().isEmpty()) phone = current.getPhone();
        if (email.trim().isEmpty()) email = current.getEmail();

        book.update(id, name, phone, email);
        System.out.println("Actualizado.");
    }

    private static void deleteContact() {
        int id = readInt("ID a eliminar: ");
        System.out.println(book.delete(id) ? "Eliminado." : "No existe ese ID.");
    }

    // ---------- utilidades de entrada/salida ----------

    private static void printList(List<Contact> list) {
        if (list.isEmpty()) {
            System.out.println("(sin resultados)");
            return;
        }
        for (Contact c : list) {   // for-each: "para cada Contact c dentro de list"
            System.out.println(c);
        }
    }

    private static String readLine(String prompt) {
        System.out.print(prompt);
        return in.nextLine();
    }

    /** Repite hasta que el usuario escriba un entero valido. */
    private static int readInt(String prompt) {
        while (true) {
            System.out.print(prompt);
            try {
                return Integer.parseInt(in.nextLine().trim());
            } catch (NumberFormatException e) {
                System.out.println("Introduce un numero valido.");
            }
        }
    }
}
```

**Por qué leo con `nextLine()` + `parseInt` y no con `nextInt()`:** `nextInt()` deja el salto de línea en el buffer y el siguiente `nextLine()` devuelve una cadena vacía. Es un bug clásico de `Scanner`, y esta forma lo evita.

## 5. POR QUÉ NO SE HIZO DE OTRA FORMA

**a) `ArrayList<Contact>` en vez de `HashMap`.** Buscar, actualizar o borrar por ID obligaría a recorrer la lista (O(n)), y borrar en medio desplaza elementos. Con el mapa, `get`/`put`/`remove` por ID son O(1) en promedio. La lista ganaría solo si el 90% de las operaciones fueran "listar todo", que además aquí igual requiere ordenar.

**b) Teléfono (o email) como clave del mapa.** Parece atractivo porque ya es único y evitaría el check de duplicados. Pero es un dato *mutable* del dominio: si el usuario edita el teléfono, tendrías que sacar la entrada y reinsertarla con la clave nueva, y cualquier referencia externa a la clave queda rota. Una clave sustituta (ID autogenerado) es estable por diseño.

**Una limitación que debes conocer:** la verificación de teléfono duplicado recorre todos los valores, así que `add` y `update` son O(n). Es una concesión consciente por simplicidad: para cientos de contactos es irrelevante, pero anula la ventaja del `HashMap` en esas dos operaciones. Que lo notes es parte del ejercicio, y la extensión de abajo trata justo eso.

## 6. EXTENSIÓN SUGERIDA (solo para pensar, no implementar)

**Índice secundario por teléfono:** mantener un segundo `Map<String, Integer>` (teléfono → ID) para que la comprobación de duplicados sea O(1).

Preguntas para diseñarlo en papel:

- ¿En qué métodos de `ContactBook` hay que tocar *ambos* mapas para que no se desincronicen?
- Al actualizar un teléfono, ¿qué entrada del índice hay que eliminar y cuál insertar, y en qué orden?
- Con dos estructuras que deben mantenerse coherentes, ¿qué ventaja tiene que solo `ContactBook` pueda modificarlas (y no `Main`)?
- ¿Cuánta memoria extra pagas y a partir de qué tamaño de agenda lo justificarías?
