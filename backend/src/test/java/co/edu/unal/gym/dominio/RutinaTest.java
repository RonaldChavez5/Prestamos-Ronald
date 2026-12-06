package co.edu.unal.gym.dominio;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Invariantes del agregado Rutina y de sus value objects (HU04). */
class RutinaTest {
    private static final UUID COACH = UUID.randomUUID();
    private static final UUID ALUMNO = UUID.randomUUID();

    private static Rutina.EjercicioRutina item(UUID ejercicioId) {
        return new Rutina.EjercicioRutina(UUID.randomUUID(), ejercicioId, new Rutina.Prescripcion(4, 10, 90), "Controlar la bajada");
    }

    private static List<Rutina.EjercicioRutina> items(int cantidad) {
        var lista = new ArrayList<Rutina.EjercicioRutina>();
        for (int i = 0; i < cantidad; i++) lista.add(item(UUID.randomUUID()));
        return lista;
    }

    private static Rutina rutina(Set<Rutina.Dia> dias, List<Rutina.EjercicioRutina> ejercicios) {
        return new Rutina(UUID.randomUUID(), COACH, ALUMNO, "Fuerza", "Ganar fuerza", dias, ejercicios, 0);
    }

    @Test
    void crear_conDatosValidos_ordenaLosDiasYNormalizaElObjetivo() {
        // Preparar
        var dias = Set.of(Rutina.Dia.VIERNES, Rutina.Dia.LUNES);

        // Actuar
        var rutina = new Rutina(UUID.randomUUID(), COACH, ALUMNO, "  Fuerza  ", null, dias, items(1), 0);

        // Comprobar
        assertEquals(List.of(Rutina.Dia.LUNES, Rutina.Dia.VIERNES), List.copyOf(rutina.dias()));
        assertEquals("Fuerza", rutina.nombre());
        assertEquals("", rutina.objetivo());
    }

    @Test
    void crear_copiaLaListaDeEjercicios_cambiosExternosNoLaAfectan() {
        // Preparar
        var lista = items(2);
        var rutina = rutina(Set.of(Rutina.Dia.LUNES), lista);

        // Actuar
        lista.clear();

        // Comprobar
        assertEquals(2, rutina.ejercicios().size());
        assertThrows(UnsupportedOperationException.class, () -> rutina.ejercicios().clear());
    }

    @Test
    void crear_sinEjercicios_rechazaLaRutina() {
        var error = assertThrows(IllegalArgumentException.class, () -> rutina(Set.of(Rutina.Dia.LUNES), List.of()));
        assertTrue(error.getMessage().startsWith("ejercicios"));
    }

    @Test
    void crear_conVeinteEjercicios_esElLimitePermitido() {
        var rutina = rutina(Set.of(Rutina.Dia.LUNES), items(Rutina.MAXIMO_EJERCICIOS));
        assertEquals(20, rutina.ejercicios().size());
    }

    @Test
    void crear_conVeintiunEjercicios_rechazaLaRutina() {
        assertThrows(IllegalArgumentException.class, () -> rutina(Set.of(Rutina.Dia.LUNES), items(21)));
    }

    @Test
    void crear_sinDiasDeEntrenamiento_rechazaLaRutina() {
        var error = assertThrows(IllegalArgumentException.class, () -> rutina(Set.of(), items(1)));
        assertTrue(error.getMessage().startsWith("dias"));
    }

    @Test
    void crear_conElMismoEjercicioDosVeces_rechazaLaRutina() {
        // Preparar
        var ejercicio = UUID.randomUUID();
        var repetidos = List.of(item(ejercicio), item(ejercicio));

        // Actuar y comprobar
        assertThrows(IllegalArgumentException.class, () -> rutina(Set.of(Rutina.Dia.LUNES), repetidos));
    }

    @Test
    void crear_conIdentificadorDeItemRepetido_rechazaLaRutina() {
        // Preparar
        var primero = item(UUID.randomUUID());
        var mismoId = new Rutina.EjercicioRutina(primero.id(), UUID.randomUUID(), primero.prescripcion(), "");

        // Actuar y comprobar
        assertThrows(IllegalArgumentException.class, () -> rutina(Set.of(Rutina.Dia.LUNES), List.of(primero, mismoId)));
    }

    @Test
    void crear_conCoachIgualAlAlumno_rechazaLaRutina() {
        assertThrows(IllegalArgumentException.class, () -> new Rutina(UUID.randomUUID(), COACH, COACH, "Fuerza", "",
                Set.of(Rutina.Dia.LUNES), items(1), 0));
    }

    @Test
    void crear_conNombreDeMasDeCienCaracteres_rechazaLaRutina() {
        assertThrows(IllegalArgumentException.class, () -> new Rutina(UUID.randomUUID(), COACH, ALUMNO, "a".repeat(101), "",
                Set.of(Rutina.Dia.LUNES), items(1), 0));
    }

    @Test
    void crear_conObjetivoDeMasDe500Caracteres_rechazaLaRutina() {
        var error = assertThrows(IllegalArgumentException.class, () -> new Rutina(UUID.randomUUID(), COACH, ALUMNO, "Fuerza",
                "o".repeat(501), Set.of(Rutina.Dia.LUNES), items(1), 0));
        assertTrue(error.getMessage().startsWith("objetivo"));
    }

    @Test
    void crear_conVersionNegativa_rechazaLaRutina() {
        assertThrows(IllegalArgumentException.class, () -> new Rutina(UUID.randomUUID(), COACH, ALUMNO, "Fuerza", "",
                Set.of(Rutina.Dia.LUNES), items(1), -1));
    }

    @Test
    void reemplazar_conservaIdentidadCoachYAlumnoEIncrementaLaVersion() {
        // Preparar
        var original = rutina(Set.of(Rutina.Dia.LUNES), items(2));

        // Actuar
        var nueva = original.reemplazar("Hipertrofia", "Volumen", Set.of(Rutina.Dia.MARTES), items(1));

        // Comprobar
        assertEquals(original.id(), nueva.id());
        assertEquals(COACH, nueva.coachId());
        assertEquals(ALUMNO, nueva.alumnoId());
        assertEquals(1L, nueva.version());
        assertEquals("Fuerza", original.nombre(), "El agregado original es inmutable");
    }

    @Test
    void incluye_respondeSoloPorLosEjerciciosDeLaRutina() {
        // Preparar
        var sentadilla = UUID.randomUUID();
        var rutina = rutina(Set.of(Rutina.Dia.LUNES), List.of(item(sentadilla)));

        // Actuar y comprobar
        assertTrue(rutina.incluye(sentadilla));
        assertFalse(rutina.incluye(UUID.randomUUID()));
    }

    @ParameterizedTest(name = "series={0}, repeticiones={1}, descanso={2}")
    @CsvSource({"0, 10, 60", "11, 10, 60", "3, 0, 60", "3, 101, 60", "3, 10, -1", "3, 10, 601"})
    void prescripcion_fueraDeRango_seRechaza(int series, int repeticiones, int descanso) {
        assertThrows(IllegalArgumentException.class, () -> new Rutina.Prescripcion(series, repeticiones, descanso));
    }

    @ParameterizedTest(name = "series={0}, repeticiones={1}, descanso={2}")
    @CsvSource({"1, 1, 0", "10, 100, 600"})
    void prescripcion_enLosLimites_seAcepta(int series, int repeticiones, int descanso) {
        var prescripcion = new Rutina.Prescripcion(series, repeticiones, descanso);
        assertEquals(series, prescripcion.series());
        assertEquals(descanso, prescripcion.descansoSegundos());
    }
}

