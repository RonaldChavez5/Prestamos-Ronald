package co.edu.unal.gym.aplicacion;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Casos de uso de registro e inicio de sesión con dobles en memoria (HU01 y HU02). */
class ServicioAutenticacionTest {
    private MemoriaAccesoRutinas memoria;
    private MemoriaAccesoRutinas.ClavesFalsas claves;
    private ServicioAutenticacion servicio;

    @BeforeEach
    void preparar() {
        memoria = new MemoriaAccesoRutinas();
        claves = new MemoriaAccesoRutinas.ClavesFalsas();
        servicio = new ServicioAutenticacion(memoria, claves, MemoriaAccesoRutinas.tokensFalsos(), MemoriaAccesoRutinas.RELOJ);
    }

    private static void esperarFallo(Fallo.Codigo codigo, Runnable accion) {
        var fallo = assertThrows(Fallo.class, accion::run);
        assertEquals(codigo, fallo.codigo());
    }

    @Test
    void registrarAlumno_siempreCreaRolAlumnoConCorreoNormalizado() {
        // Actuar
        var usuario = servicio.registrarAlumno("Ana Pérez", "  Ana@Correo.Test ", "claveSegura1");

        // Comprobar
        assertEquals(Acceso.Rol.ALUMNO, usuario.rol());
        assertEquals("ana@correo.test", usuario.correo());
        assertFalse(usuario.hashClave().contains("claveSegura1"), "La clave nunca se guarda en texto plano");
    }

    @Test
    void registrarAlumno_conCorreoYaRegistrado_respondeConflicto() {
        // Preparar
        servicio.registrarAlumno("Ana", "ana@correo.test", "claveSegura1");

        // Actuar y comprobar
        esperarFallo(Fallo.Codigo.CONFLICTO, () -> servicio.registrarAlumno("Otra", "ANA@correo.test", "claveSegura1"));
    }

    @Test
    void iniciarSesion_conCredencialesValidas_emiteTokenParaEseUsuario() {
        // Preparar
        var alumno = servicio.registrarAlumno("Ana", "ana@correo.test", "claveSegura1");

        // Actuar
        var sesion = servicio.iniciarSesion("ANA@correo.test", "claveSegura1");

        // Comprobar
        assertEquals(alumno.id(), sesion.usuario().id());
        assertEquals("token-" + alumno.id(), sesion.token().valor());
    }

    @Test
    void iniciarSesion_conClaveIncorrecta_respondeNoAutenticadoConMensajeGenerico() {
        // Preparar
        servicio.registrarAlumno("Ana", "ana@correo.test", "claveSegura1");

        // Actuar
        var fallo = assertThrows(Fallo.class, () -> servicio.iniciarSesion("ana@correo.test", "otraClave1"));

        // Comprobar
        assertEquals(Fallo.Codigo.NO_AUTENTICADO, fallo.codigo());
        assertEquals("Credenciales inválidas", fallo.detalle());
    }

    @Test
    void iniciarSesion_conCorreoInexistente_igualComparaContraElHashSenuelo() {
        // Preparar
        int comparacionesAntes = claves.comparaciones;

        // Actuar
        var fallo = assertThrows(Fallo.class, () -> servicio.iniciarSesion("nadie@correo.test", "claveSegura1"));

        // Comprobar: mismo mensaje y una comparación, para no revelar por tiempo qué correos existen
        assertEquals("Credenciales inválidas", fallo.detalle());
        assertEquals(comparacionesAntes + 1, claves.comparaciones);
    }

    @Test
    void iniciarSesion_conCorreoMalFormadoOVacio_respondeNoAutenticado() {
        esperarFallo(Fallo.Codigo.NO_AUTENTICADO, () -> servicio.iniciarSesion("sin-arroba", "claveSegura1"));
        esperarFallo(Fallo.Codigo.NO_AUTENTICADO, () -> servicio.iniciarSesion(null, "claveSegura1"));
    }

    @Test
    void perfil_sinIdentidad_respondeNoAutenticado() {
        esperarFallo(Fallo.Codigo.NO_AUTENTICADO, () -> servicio.perfil(null));
    }

    @Test
    void perfil_conRolDistintoAlAlmacenado_respondeNoAutenticado() {
        // Preparar: un token que dice COACH para un usuario que en realidad es ALUMNO
        var alumno = servicio.registrarAlumno("Ana", "ana@correo.test", "claveSegura1");
        var identidadFalsa = new Acceso.Identidad(alumno.id(), Acceso.Rol.COACH);

        // Actuar y comprobar
        esperarFallo(Fallo.Codigo.NO_AUTENTICADO, () -> servicio.perfil(identidadFalsa));
    }

    @Test
    void asegurarCoach_esIdempotente() {
        // Preparar
        var primero = servicio.asegurarCoach("Coach", "coach@gym.test", "CoachSeguro1");

        // Actuar
        var segundo = servicio.asegurarCoach("Coach", "COACH@gym.test", "CoachSeguro1");

        // Comprobar
        assertEquals(primero.id(), segundo.id());
        assertEquals(Acceso.Rol.COACH, segundo.rol());
    }

    @Test
    void asegurarCoach_conCorreoDeUnAlumno_noLoConvierteEnCoach() {
        // Preparar
        servicio.registrarAlumno("Ana", "ana@correo.test", "claveSegura1");

        // Actuar
        var error = assertThrows(IllegalStateException.class,
                () -> servicio.asegurarCoach("X", "ana@correo.test", "claveSegura1"));

        // Comprobar
        assertTrue(error.getMessage().contains("alumno"));
    }
}

