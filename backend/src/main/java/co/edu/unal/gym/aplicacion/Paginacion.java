package co.edu.unal.gym.aplicacion;

/** Misma regla de paginación que alimentación (RN08): offset no negativo y límite de 1 a 50. */
final class Paginacion {
    static final int MAXIMO = 50;

    private Paginacion() { }

    static void validar(int offset, int limite) {
        if (offset < 0 || limite < 1 || limite > MAXIMO) throw new IllegalArgumentException("Paginación inválida");
    }
}

