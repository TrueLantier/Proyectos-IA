package simples.gestoresyotros.simuladordeinventario;

/** Categorias cerradas: el compilador impide valores inventados. */
public enum Category {
    FOOD("Alimentacion"),
    DRINKS("Bebidas"),
    CLEANING("Limpieza"),
    OTHER("Otros");

    private final String label; // un enum puede tener campos y metodos

    Category(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
