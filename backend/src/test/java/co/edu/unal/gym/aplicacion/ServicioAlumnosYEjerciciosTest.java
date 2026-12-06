package co.edu.unal.gym.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.unal.gym.dominio.Ejercicio;
import co.edu.unal.gym.dominio.Usuario;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Relación coach–alumno (HU03) y catálogo de ejercicios con el fake en memoria. */
class ServicioAlumnosYEjerciciosTest {
    private MemoriaAccesoRutinas memoria;
    private ServicioAlumnos alumnos;
    private ServicioEjercicios ejercicios;
    private Acceso.Identidad coach;
    private Acceso.Identidad otroCoach;
    private Acceso.Identidad alumno;
    private Usuario ana;

    @BeforeEach
    void preparar() {
        memoria = new MemoriaAccesoRutinas();
        var auth = new ServicioAutenticacion(memoria, new MemoriaAccesoRutinas.ClavesFalsas(),
                MemoriaAccesoRutinas.tokensFalsos(), MemoriaAccesoRutinas.RELOJ);
        alumnos = new ServicioAlumnos(memoria, MemoriaAccesoRutinas.RELOJ);
        ejercicios = new ServicioEjercicios(memoria, memoria);
        coach = new Acceso.Identidad(auth.asegurarCoach("Coach", "coach@gym.test", "CoachSeguro1").id(), Acceso.Rol.COACH);
        otroCoach = new Acceso.Identidad(auth.asegurarCoach("Otro", "otro@gym.test", "CoachSeguro2").id(), Acceso.Rol.COACH);
        ana = auth.registrarAlumno("Ana Pérez", "ana@correo.test", "claveSegura1");
        alumno = new Acceso.Identidad(ana.id(), Acceso.Rol.ALUMNO);
    }

    private static Fallo.Codigo codigo(Runnable accion) {
        return assertThrows(Fallo.class, accion::run).codigo();
    }

    @Test
    void asignar_alumnoSinCoach_creaLaRelacionYApareceEnLaLista() {
        // Actuar
        var resultado = alumnos.asignar(coach, "ANA@correo.test");

        // Comprobar
        assertTrue(resultado.nueva());
        assertEquals(ana.id(), resultado.alumno().id());
        assertEquals(1, alumnos.listar(coach, 0, 10).size());
    }

    @Test
    void asignar_elMismoAlumnoDosVeces_esIdempotente() {
        // Preparar
        alumnos.asignar(coach, "ana@correo.test");

        // Actuar
        var repetida = alumnos.asignar(coach, "ana@correo.test");

        // Comprobar
        assertFalse(repetida.nueva());
        assertEquals(1, alumnos.listar(coach, 0, 10).size());
    }

    @Test
    void asignar_alumnoQueYaTieneOtroCoach_respondeConflictoYConservaLaRelacion() {
        // Preparar
        alumnos.asignar(coach, "ana@correo.test");

        // Actuar
        var resultado = codigo(() -> alumnos.asignar(otroCoach, "ana@correo.test"));

        // Comprobar
        assertEquals(Fallo.Codigo.CONFLICTO, resultado);
        assertEquals(coach.usuarioId(), memoria.asignacionDe(ana.id()).orElseThrow().coachId());
    }

    @Test
    void asignar_correoInexistenteOdeUnCoach_respondeNoEncontrado() {
        assertEquals(Fallo.Codigo.NO_ENCONTRADO, codigo(() -> alumnos.asignar(coach, "nadie@correo.test")));
        assertEquals(Fallo.Codigo.NO_ENCONTRADO, codigo(() -> alumnos.asignar(coach, "otro@gym.test")));
    }

    @Test
    void asignarYListar_desdeUnaSesionDeAlumno_respondeProhibido() {
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> alumnos.asignar(alumno, "ana@correo.test")));
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> alumnos.listar(alumno, 0, 10)));
    }

    @Test
    void consultar_alumnoDeOtroCoach_respondeProhibidoSinRevelarSiExiste() {
        // Preparar
        alumnos.asignar(coach, "ana@correo.test");

        // Actuar y comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> alumnos.consultar(otroCoach, ana.id())));
        assertEquals(ana.correo(), alumnos.consultar(coach, ana.id()).correo());
    }

    @Test
    void listar_conPaginacionFueraDeRango_seRechaza() {
        assertThrows(IllegalArgumentException.class, () -> alumnos.listar(coach, -1, 10));
        assertThrows(IllegalArgumentException.class, () -> alumnos.listar(coach, 0, 51));
    }

    @Test
    void revocar_relacionAjena_respondeProhibido_yLaPropiaDejaLaListaVacia() {
        // Preparar
        alumnos.asignar(coach, "ana@correo.test");

        // Actuar y comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> alumnos.revocar(otroCoach, ana.id())));
        alumnos.revocar(coach, ana.id());
        assertEquals(0, alumnos.listar(coach, 0, 10).size());
    }

    @Test
    void crearEjercicio_soloLoHaceUnCoachYQuedaEnSuCatalogo() {
        // Actuar
        var sentadilla = ejercicios.crear(coach, "Sentadilla", Ejercicio.GrupoMuscular.PIERNAS);
        ejercicios.crear(otroCoach, "Press banca", Ejercicio.GrupoMuscular.PECHO);

        // Comprobar
        assertEquals(1, ejercicios.listar(coach, 0, 50).size());
        assertEquals(sentadilla, ejercicios.consultar(coach, sentadilla.id()));
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> ejercicios.crear(alumno, "Plancha", Ejercicio.GrupoMuscular.CORE)));
    }

    @Test
    void consultarEjercicio_ajenoOFueraDeLaRutinaDelAlumno_respondeProhibido() {
        // Preparar
        var ajeno = ejercicios.crear(otroCoach, "Press banca", Ejercicio.GrupoMuscular.PECHO);
        var propio = ejercicios.crear(coach, "Sentadilla", Ejercicio.GrupoMuscular.PIERNAS);
        alumnos.asignar(coach, "ana@correo.test");

        // Actuar y comprobar
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> ejercicios.consultar(coach, ajeno.id())));
        assertEquals(Fallo.Codigo.PROHIBIDO, codigo(() -> ejercicios.consultar(alumno, propio.id())));
        assertEquals(Fallo.Codigo.NO_ENCONTRADO, codigo(() -> ejercicios.consultar(coach, java.util.UUID.randomUUID())));
    }
}

