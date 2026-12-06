package co.edu.unal.gym.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.edu.unal.gym.dominio.Rutina;
import co.edu.unal.gym.dominio.Usuario;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Casos de uso con mocks de Mockito: además del resultado, verifican las interacciones con los puertos.
 * La regla común: si una validación o un permiso falla, no se guarda ni se emite nada.
 */
class CasosDeUsoConMocksTest {
    private static final UUID COACH = UUID.randomUUID();
    private static final UUID ALUMNO = UUID.randomUUID();
    private static final UUID EJERCICIO = UUID.randomUUID();
    private static final Acceso.Identidad IDENTIDAD_COACH = new Acceso.Identidad(COACH, Acceso.Rol.COACH);

    private ServicioRutinas.Repositorio rutinas;
    private Acceso acceso;
    private ServicioRutinas servicioRutinas;

    @BeforeEach
    void preparar() {
        rutinas = mock(ServicioRutinas.Repositorio.class);
        acceso = mock(Acceso.class);
        servicioRutinas = new ServicioRutinas(rutinas, acceso);
    }

    private static Fallo.Codigo codigo(Runnable accion) {
        return assertThrows(Fallo.class, accion::run).codigo();
    }

    @Test
    void crearRutina_conEjercicioDeOtroCoach_respondeProhibidoYNoGuarda() {
        // Preparar
        when(acceso.alumnoAsignado(COACH, ALUMNO)).thenReturn(true);
        when(acceso.ejercicioDelCoach(COACH, EJERCICIO)).thenReturn(false);

        // Actuar
        var resultado = codigo(() -> servicioRutinas.crear(IDENTIDAD_COACH, ALUMNO, MemoriaAccesoRutinas.datos(EJERCICIO)));

        // Comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, resultado);
        verify(rutinas, never()).insertar(any());
    }

    @Test
    void crearRutina_paraAlumnoNoAsignado_noConsultaElCatalogoNiGuarda() {
        // Preparar
        when(acceso.alumnoAsignado(COACH, ALUMNO)).thenReturn(false);

        // Actuar
        var resultado = codigo(() -> servicioRutinas.crear(IDENTIDAD_COACH, ALUMNO, MemoriaAccesoRutinas.datos(EJERCICIO)));

        // Comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, resultado);
        verify(acceso, never()).ejercicioDelCoach(any(), any());
        verify(rutinas, never()).insertar(any());
    }

    @Test
    void crearRutina_valida_seGuardaUnaSolaVezConVersionCero() {
        // Preparar
        when(acceso.alumnoAsignado(COACH, ALUMNO)).thenReturn(true);
        when(acceso.ejercicioDelCoach(COACH, EJERCICIO)).thenReturn(true);
        when(rutinas.insertar(any())).thenReturn(true);

        // Actuar
        var rutina = servicioRutinas.crear(IDENTIDAD_COACH, ALUMNO, MemoriaAccesoRutinas.datos(EJERCICIO));

        // Comprobar
        assertEquals(0L, rutina.version());
        verify(rutinas).insertar(rutina);
    }

    @Test
    void actualizarRutina_conVersionObsoleta_respondeConflictoSinIntentarElUpdate() {
        // Preparar: la rutina guardada ya va en la versión 3
        var guardada = new Rutina(UUID.randomUUID(), COACH, ALUMNO, "Fuerza", "", Set.of(Rutina.Dia.LUNES),
                java.util.List.of(MemoriaAccesoRutinas.item(EJERCICIO)), 3);
        when(rutinas.buscar(guardada.id())).thenReturn(Optional.of(guardada));
        when(acceso.alumnoAsignado(COACH, ALUMNO)).thenReturn(true);

        // Actuar
        var resultado = codigo(() -> servicioRutinas.actualizar(IDENTIDAD_COACH, guardada.id(), 2,
                MemoriaAccesoRutinas.datos(EJERCICIO)));

        // Comprobar
        assertEquals(Fallo.Codigo.CONFLICTO, resultado);
        verify(rutinas, never()).reemplazar(any(), anyLong());
    }

    @Test
    void registrarAlumno_conClaveInvalida_noCifraNiInserta() {
        // Preparar
        var usuarios = mock(ServicioAutenticacion.Usuarios.class);
        var claves = mock(ServicioAutenticacion.Claves.class);
        when(claves.cifrar(anyString())).thenReturn("$2a$12$senuelo");
        var servicio = new ServicioAutenticacion(usuarios, claves, mock(ServicioAutenticacion.Tokens.class),
                MemoriaAccesoRutinas.RELOJ);

        // Actuar
        assertThrows(IllegalArgumentException.class, () -> servicio.registrarAlumno("Ana", "ana@correo.test", "corta"));

        // Comprobar: solo se cifró la clave señuelo del constructor, nunca la del usuario
        verify(claves, never()).cifrar("corta");
        verify(usuarios, never()).insertar(any());
    }

    @Test
    void iniciarSesion_conClaveIncorrecta_noEmiteToken() {
        // Preparar
        var usuario = new Usuario(UUID.randomUUID(), "Ana", "ana@correo.test", "$2a$12$hashReal", Acceso.Rol.ALUMNO, Instant.EPOCH);
        var usuarios = mock(ServicioAutenticacion.Usuarios.class);
        var claves = mock(ServicioAutenticacion.Claves.class);
        var tokens = mock(ServicioAutenticacion.Tokens.class);
        when(claves.cifrar(anyString())).thenReturn("$2a$12$senuelo");
        when(usuarios.porCorreo("ana@correo.test")).thenReturn(Optional.of(usuario));
        when(claves.coincide("incorrecta1", "$2a$12$hashReal")).thenReturn(false);
        var servicio = new ServicioAutenticacion(usuarios, claves, tokens, MemoriaAccesoRutinas.RELOJ);

        // Actuar
        var resultado = codigo(() -> servicio.iniciarSesion("ana@correo.test", "incorrecta1"));

        // Comprobar
        assertEquals(Fallo.Codigo.NO_AUTENTICADO, resultado);
        verify(tokens, never()).emitir(any());
    }
}

