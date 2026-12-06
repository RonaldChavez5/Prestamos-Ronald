package co.edu.unal.gym.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.unal.gym.dominio.Ejercicio;
import co.edu.unal.gym.dominio.Rutina;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** CRUD de rutinas con permisos y control optimista de versión (HU04 y HU05), con el fake en memoria. */
class ServicioRutinasTest {
    private MemoriaAccesoRutinas memoria;
    private ServicioAlumnos alumnos;
    private ServicioEjercicios ejercicios;
    private ServicioRutinas rutinas;
    private Acceso.Identidad coach;
    private Acceso.Identidad otroCoach;
    private Acceso.Identidad alumno;
    private UUID alumnoId;
    private Ejercicio sentadilla;
    private Ejercicio remo;
    private Ejercicio ajeno;

    @BeforeEach
    void preparar() {
        memoria = new MemoriaAccesoRutinas();
        var auth = new ServicioAutenticacion(memoria, new MemoriaAccesoRutinas.ClavesFalsas(),
                MemoriaAccesoRutinas.tokensFalsos(), MemoriaAccesoRutinas.RELOJ);
        alumnos = new ServicioAlumnos(memoria, MemoriaAccesoRutinas.RELOJ);
        ejercicios = new ServicioEjercicios(memoria, memoria);
        rutinas = new ServicioRutinas(memoria.repositorioRutinas, memoria);
        coach = new Acceso.Identidad(auth.asegurarCoach("Coach", "coach@gym.test", "CoachSeguro1").id(), Acceso.Rol.COACH);
        otroCoach = new Acceso.Identidad(auth.asegurarCoach("Otro", "otro@gym.test", "CoachSeguro2").id(), Acceso.Rol.COACH);
        alumnoId = auth.registrarAlumno("Ana", "ana@correo.test", "claveSegura1").id();
        alumno = new Acceso.Identidad(alumnoId, Acceso.Rol.ALUMNO);
        alumnos.asignar(coach, "ana@correo.test");
        sentadilla = ejercicios.crear(coach, "Sentadilla", Ejercicio.GrupoMuscular.PIERNAS);
        remo = ejercicios.crear(coach, "Remo con barra", Ejercicio.GrupoMuscular.ESPALDA);
        ajeno = ejercicios.crear(otroCoach, "Press banca", Ejercicio.GrupoMuscular.PECHO);
    }

    private Rutina crearRutina() {
        return rutinas.crear(coach, alumnoId, MemoriaAccesoRutinas.datos(sentadilla.id(), remo.id()));
    }

    private static Fallo.Codigo codigo(Runnable accion) {
        return assertThrows(Fallo.class, accion::run).codigo();
    }

    @Test
    void crear_conAlumnoAsignadoYEjerciciosPropios_guardaConVersionCeroEnElOrdenEnviado() {
        // Actuar
        var rutina = crearRutina();

        // Comprobar
        assertEquals(0L, rutina.version());
        assertEquals(sentadilla.id(), rutina.ejercicios().get(0).ejercicioId());
        assertEquals(remo.id(), rutina.ejercicios().get(1).ejercicioId());
        assertEquals(rutina, rutinas.consultar(coach, rutina.id()));
    }

    @Test
    void crear_desdeSesionDeAlumnoOCoachSinRelacion_respondeProhibido() {
        assertEquals(Fallo.Codigo.PROHIBIDO,
                codigo(() -> rutinas.crear(alumno, alumnoId, MemoriaAccesoRutinas.datos(sentadilla.id()))));
        assertEquals(Fallo.Codigo.PROHIBIDO,
                codigo(() -> rutinas.crear(otroCoach, alumnoId, MemoriaAccesoRutinas.datos(ajeno.id()))));
        assertTrue(memoria.rutinas.isEmpty());
    }

    @Test
    void consultar_sinIdentidad_respondeNoAutenticado() {
        var rutina = crearRutina();
        assertEquals(Fallo.Codigo.NO_AUTENTICADO, codigo(() -> rutinas.consultar(null, rutina.id())));
    }

    @Test
    void consultar_rutinaInexistente_respondeNoEncontrado() {
        assertEquals(Fallo.Codigo.NO_ENCONTRADO, codigo(() -> rutinas.consultar(coach, UUID.randomUUID())));
    }

    @Test
    void consultar_porOtroCoachUOtroAlumno_respondeProhibido() {
        var rutina = crearRutina();
        var otroAlumno = new Acceso.Identidad(UUID.randomUUID(), Acceso.Rol.ALUMNO);
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.consultar(otroCoach, rutina.id())));
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.consultar(otroAlumno, rutina.id())));
    }

    @Test
    void listarMias_devuelveLasDelAlumno_yEsExclusivoDelRolAlumno() {
        // Preparar
        crearRutina();

        // Actuar y comprobar
        assertEquals(1, rutinas.listarMias(alumno, 0, 10).size());
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.listarMias(coach, 0, 10)));
    }

    @Test
    void listar_alumnoAjenoOPaginaDeMasDe50_seRechaza() {
        crearRutina();
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.listar(otroCoach, alumnoId, 0, 10)));
        assertThrows(IllegalArgumentException.class, () -> rutinas.listar(coach, alumnoId, 0, 51));
        assertEquals(1, rutinas.listar(coach, alumnoId, 0, 10).size());
    }

    @Test
    void actualizar_conVersionVigente_conservaIdentidadEIncrementaVersion() {
        // Preparar
        var rutina = crearRutina();

        // Actuar
        var nueva = rutinas.actualizar(coach, rutina.id(), 0, MemoriaAccesoRutinas.datos(remo.id()));

        // Comprobar
        assertEquals(rutina.id(), nueva.id());
        assertEquals(alumnoId, nueva.alumnoId());
        assertEquals(1L, nueva.version());
        assertEquals(1, rutinas.consultar(alumno, rutina.id()).ejercicios().size());
    }

    @Test
    void actualizar_conVersionObsoletaOEjercicioAjeno_seRechazaYNoCambiaNada() {
        // Preparar
        var rutina = crearRutina();

        // Actuar y comprobar
        assertEquals(Fallo.Codigo.CONFLICTO,
                codigo(() -> rutinas.actualizar(coach, rutina.id(), 5, MemoriaAccesoRutinas.datos(remo.id()))));
        assertEquals(Fallo.Codigo.PROHIBIDO,
                codigo(() -> rutinas.actualizar(coach, rutina.id(), 0, MemoriaAccesoRutinas.datos(ajeno.id()))));
        assertEquals(0L, rutinas.consultar(coach, rutina.id()).version());
    }

    @Test
    void actualizar_cuandoOtraSesionGuardaAntes_respondeConflicto() {
        // Preparar: el UPDATE ... WHERE version = ? no afecta filas
        var rutina = crearRutina();
        memoria.rechazarCambio = true;

        // Actuar
        var resultado = codigo(() -> rutinas.actualizar(coach, rutina.id(), 0, MemoriaAccesoRutinas.datos(remo.id())));

        // Comprobar
        assertEquals(Fallo.Codigo.CONFLICTO, resultado);
        assertEquals(0L, rutinas.consultar(coach, rutina.id()).version());
    }

    @Test
    void eliminar_desdeAlumnoOConVersionObsoleta_seRechaza_yConLaVigenteBorra() {
        // Preparar
        var rutina = crearRutina();

        // Actuar y comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.eliminar(alumno, rutina.id(), 0)));
        assertEquals(Fallo.Codigo.CONFLICTO, codigo(() -> rutinas.eliminar(coach, rutina.id(), 7)));
        rutinas.eliminar(coach, rutina.id(), 0);
        assertEquals(Fallo.Codigo.NO_ENCONTRADO, codigo(() -> rutinas.consultar(coach, rutina.id())));
    }

    @Test
    void revocarLaRelacion_bloqueaElAccesoSinBorrarLosDatos() {
        // Preparar
        var rutina = crearRutina();

        // Actuar
        alumnos.revocar(coach, alumnoId);

        // Comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.consultar(alumno, rutina.id())));
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> rutinas.consultar(coach, rutina.id())));
        assertEquals(0, rutinas.listarMias(alumno, 0, 10).size());
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> ejercicios.consultar(alumno, sentadilla.id())));
        assertTrue(memoria.rutinas.containsKey(rutina.id()), "Los datos se conservan");
    }

    @Test
    void alumnoConsultaUnEjercicioDeSuRutina_estaPermitido() {
        crearRutina();
        assertEquals(sentadilla, ejercicios.consultar(alumno, sentadilla.id()));
    }
}

