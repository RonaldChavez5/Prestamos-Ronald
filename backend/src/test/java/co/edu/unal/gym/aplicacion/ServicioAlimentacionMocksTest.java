package co.edu.unal.gym.aplicacion;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import co.edu.unal.gym.dominio.PlanAlimentacion;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ServicioAlimentacionMocksTest {
    private final ServicioAlimentacion.Repositorio repo = mock(ServicioAlimentacion.Repositorio.class);
    private final Acceso acceso = mock(Acceso.class);
    private final ServicioAlimentacion servicio = new ServicioAlimentacion(repo, acceso);
    private final UUID coachId = UUID.randomUUID();
    private final UUID alumnoId = UUID.randomUUID();
    private final Acceso.Identidad coach = new Acceso.Identidad(coachId, Acceso.Rol.COACH);
    private final ServicioAlimentacion.Datos datos = new ServicioAlimentacion.Datos("Semanal", LocalDate.of(2026,12,1), LocalDate.of(2026,12,7), List.of(new PlanAlimentacion.Comida(UUID.randomUUID(), "Desayuno", LocalTime.of(7,0), List.of(new PlanAlimentacion.Porcion("Avena", BigDecimal.TEN, PlanAlimentacion.Unidad.GRAMOS)))), "Agua");
    private PlanAlimentacion plan(UUID autor) {
        return new PlanAlimentacion(UUID.randomUUID(), autor, alumnoId, datos.nombre(), datos.inicio(), datos.fin(), datos.comidas(), datos.indicaciones(), 0);
    }
    @Test void creaUnaSolaVezDespuesDeComprobarAsignacion() {
        when(acceso.alumnoAsignado(coachId, alumnoId)).thenReturn(true);
        when(repo.insertar(any())).thenReturn(true);
        var creado = servicio.crear(coach, alumnoId, datos);
        assertEquals(coachId, creado.coachId()); assertEquals(alumnoId, creado.alumnoId()); assertEquals(0, creado.version());
        var orden = inOrder(acceso, repo);
        orden.verify(acceso).alumnoAsignado(coachId, alumnoId);
        orden.verify(repo).insertar(creado);
        verifyNoMoreInteractions(repo);
    }
    @Test void noEscribeSiElAlumnoNoEstaAsignado() {
        var fallo = assertThrows(Fallo.class, () -> servicio.crear(coach, alumnoId, datos));
        assertEquals(Fallo.Codigo.PROHIBIDO, fallo.codigo());
        verifyNoInteractions(repo);
    }
    @Test void actualizaConVersionEsperadaYLaIncrementa() {
        var anterior = plan(coachId);
        when(repo.buscar(anterior.id())).thenReturn(Optional.of(anterior));
        when(acceso.alumnoAsignado(coachId, alumnoId)).thenReturn(true);
        when(repo.reemplazar(any(), eq(0L))).thenReturn(true);
        var actualizado = servicio.actualizar(coach, anterior.id(), 0, datos);
        assertEquals(1, actualizado.version());
        verify(repo).reemplazar(actualizado, 0);
        verify(repo, never()).insertar(any());
    }
    @Test void versionObsoletaNoEscribe() {
        var anterior = plan(coachId);
        when(repo.buscar(anterior.id())).thenReturn(Optional.of(anterior));
        when(acceso.alumnoAsignado(coachId, alumnoId)).thenReturn(true);
        var fallo = assertThrows(Fallo.class, () -> servicio.actualizar(coach, anterior.id(), 1, datos));
        assertEquals(Fallo.Codigo.CONFLICTO, fallo.codigo());
        verify(repo, never()).reemplazar(any(), anyLong());
    }
    @Test void listaDeCoachExcluyePlanesDeOtroCoach() {
        var propio = plan(coachId); var ajeno = plan(UUID.randomUUID());
        when(acceso.alumnoAsignado(coachId, alumnoId)).thenReturn(true);
        when(acceso.alumnoAsignado(ajeno.coachId(), alumnoId)).thenReturn(true);
        when(repo.listar(alumnoId, 0, 20)).thenReturn(List.of(propio, ajeno));
        assertEquals(List.of(propio), servicio.listar(coach, alumnoId, 0, 20));
        verify(repo).listar(alumnoId, 0, 20);
    }
}

