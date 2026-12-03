package intermedios.perfiladorcalidaddatos.profiler.model;

public enum IssueCategory {
    FORMAT("Formato"),
    COMPLETENESS("Completitud"),
    BUSINESS("Negocio"),
    DUPLICATION("Duplicidad");

    private final String label;

    IssueCategory(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
