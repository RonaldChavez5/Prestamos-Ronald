package co.edu.unal.gym.dominio;

import static org.junit.jupiter.api.Assertions.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PlanAlimentacionTest {
    private final LocalDate inicio = LocalDate.of(2026, 12, 1);
    private PlanAlimentacion.Porcion porcion() {
        return new PlanAlimentacion.Porcion(" Avena ", new BigDecimal("50.25"), PlanAlimentacion.Unidad.GRAMOS);
    }
    private PlanAlimentacion.Comida comida() {
        return new PlanAlimentacion.Comida(UUID.randomUUID(), " Desayuno ", LocalTime.of(7, 0), List.of(porcion()));
    }
    private PlanAlimentacion plan(LocalDate fin, List<PlanAlimentacion.Comida> comidas) {
        return new PlanAlimentacion(UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), " Semanal ", inicio, fin, comidas, " Agua ", 0);
    }
    @Test void normalizaTextosYConservaCantidades() {
        var resultado = plan(inicio, List.of(comida()));
        assertEquals("Semanal", resultado.nombre());
        assertEquals("Desayuno", resultado.comidas().get(0).nombre());
        assertEquals("Avena", resultado.comidas().get(0).porciones().get(0).alimento());
        assertEquals(new BigDecimal("50.25"), resultado.comidas().get(0).porciones().get(0).cantidad());
        assertEquals("Agua", resultado.indicaciones());
    }
    @Test void rechazaVigenciaInvertida() {
        var comidas = List.of(comida());
        assertThrows(IllegalArgumentException.class, () -> plan(inicio.minusDays(1), comidas));
    }
    @Test void rechazaPlanSinComidas() {
        assertThrows(IllegalArgumentException.class, () -> plan(inicio, List.of()));
    }
    @Test void rechazaIdentidadesDeComidaDuplicadas() {
        var comida = comida();
        assertThrows(IllegalArgumentException.class, () -> plan(inicio, List.of(comida, comida)));
    }
    @ParameterizedTest @ValueSource(strings = {"0", "-1", "10000.01", "0.001"})
    void rechazaCantidadFueraDelContrato(String cantidad) {
        var valor = new BigDecimal(cantidad);
        assertThrows(IllegalArgumentException.class, () -> new PlanAlimentacion.Porcion("Avena", valor, PlanAlimentacion.Unidad.GRAMOS));
    }
    @Test void copiaLasListasParaMantenerElAgregadoInmutable() {
        var comidas = new ArrayList<>(List.of(comida()));
        var resultado = plan(inicio, comidas);
        comidas.clear();
        assertEquals(1, resultado.comidas().size());
        assertThrows(UnsupportedOperationException.class, () -> resultado.comidas().clear());
    }
    @Test void rechazaComidaSinPorciones() {
        assertThrows(IllegalArgumentException.class, () -> new PlanAlimentacion.Comida(UUID.randomUUID(), "Cena", LocalTime.NOON, List.of()));
    }
}

