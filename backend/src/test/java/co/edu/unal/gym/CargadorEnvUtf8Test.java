package co.edu.unal.gym;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.unal.gym.infraestructura.configuracion.CargadorEnvUtf8;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;

/**
 * Regresión del hallazgo de depuración del Prototipo 2: Spring Boot leía backend/.env como ISO-8859-1
 * y "Ana Pérez" llegaba al cliente como "Ana PÃ©rez".
 */
class CargadorEnvUtf8Test {
    private final CargadorEnvUtf8 cargador = new CargadorEnvUtf8();

    @Test
    void cargar_envEnUtf8_conservaTildesYEnies() throws Exception {
        // Preparar: un .env típico, escrito en UTF-8
        var contenido = """
                # Datos de demostración
                COACH_NOMBRE=Coach de demostración
                DEMO_ALUMNO_NOMBRE=Ana Pérez Muñoz
                JWT_SECRET=abc123
                """;
        var recurso = new ByteArrayResource(contenido.getBytes(StandardCharsets.UTF_8));

        // Actuar
        var fuentes = cargador.load("env", recurso);

        // Comprobar
        assertEquals(1, fuentes.size());
        var fuente = fuentes.get(0);
        assertEquals("Ana Pérez Muñoz", fuente.getProperty("DEMO_ALUMNO_NOMBRE"));
        assertEquals("Coach de demostración", fuente.getProperty("COACH_NOMBRE"));
        assertEquals("abc123", fuente.getProperty("JWT_SECRET"));
    }

    @Test
    void cargar_envVacioOSoloComentarios_noAgregaFuentes() throws Exception {
        var recurso = new ByteArrayResource("# sin variables\n\n".getBytes(StandardCharsets.UTF_8));
        assertTrue(cargador.load("env", recurso).isEmpty());
    }

    @Test
    void atiendeLaExtensionEnvDeSpringConfigImport() {
        assertArrayEquals(new String[] {"env"}, cargador.getFileExtensions());
    }
}

