package co.edu.unal.gym.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Invariantes de la relación coach–alumno (HU03) y del catálogo de ejercicios. */
class AsignacionYEjercicioTest {

    @Test
    void asignacion_deUnUsuarioConsigoMismo_seRechaza() {
        var mismo = UUID.randomUUID();
        assertThrows(IllegalArgumentException.class, () -> new Asignacion(mismo, mismo, Instant.EPOCH));
    }

    @Test
    void asignacion_entreCoachYAlumnoDistintos_conservaLaFecha() {
        var desde = Instant.parse("2026-12-01T12:00:00Z");
        var asignacion = new Asignacion(UUID.randomUUID(), UUID.randomUUID(), desde);
        assertEquals(desde, asignacion.desde());
    }

    @Test
    void ejercicio_conNombreEnBlanco_seRechaza() {
        assertThrows(IllegalArgumentException.class,
                () -> new Ejercicio(UUID.randomUUID(), UUID.randomUUID(), "   ", Ejercicio.GrupoMuscular.CORE));
    }

    @Test
    void ejercicio_sinGrupoMuscular_seRechaza() {
        assertThrows(NullPointerException.class,
                () -> new Ejercicio(UUID.randomUUID(), UUID.randomUUID(), "Plancha", null));
    }

    @Test
    void ejercicio_recortaEspaciosDelNombre() {
        var ejercicio = new Ejercicio(UUID.randomUUID(), UUID.randomUUID(), "  Sentadilla ", Ejercicio.GrupoMuscular.PIERNAS);
        assertEquals("Sentadilla", ejercicio.nombre());
    }
}

