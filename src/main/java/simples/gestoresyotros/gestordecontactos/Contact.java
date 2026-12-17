package simples.gestoresyotros.gestordecontactos;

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
