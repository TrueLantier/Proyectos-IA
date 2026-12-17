package simples.gestoresyotros.gestordecontactos;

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
