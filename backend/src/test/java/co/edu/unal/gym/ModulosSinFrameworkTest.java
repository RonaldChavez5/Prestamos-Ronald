package co.edu.unal.gym;

import org.junit.jupiter.api.Test;

/**
 * Ejecuta con Maven la suite sin dependencias del módulo de alimentación y contenido (ModuloTest).
 * Las pruebas de acceso, alumnos, ejercicios y rutinas ya son casos JUnit independientes
 * en los paquetes dominio y aplicacion de src/test.
 */
class ModulosSinFrameworkTest {

    @Test
    void alimentacionYContenido() {
        ModuloTest.main(new String[0]);
    }
}

