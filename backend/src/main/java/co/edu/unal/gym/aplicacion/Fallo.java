package co.edu.unal.gym.aplicacion;

public final class Fallo extends RuntimeException {
    public enum Codigo { NO_AUTENTICADO, PROHIBIDO, NO_ENCONTRADO, CONFLICTO }
    private final Codigo codigo;
    private final String detalle;

    public Fallo(Codigo codigo) {
        this(codigo, null);
    }

    /** El detalle se muestra al cliente: nunca debe contener datos internos. */
    public Fallo(Codigo codigo, String detalle) {
        super(codigo.name());
        this.codigo = codigo;
        this.detalle = detalle;
    }

    public Codigo codigo() { return codigo; }

    public String detalle() { return detalle; }
}

