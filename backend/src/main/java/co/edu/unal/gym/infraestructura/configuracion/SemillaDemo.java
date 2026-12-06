package co.edu.unal.gym.infraestructura.configuracion;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.Fallo;
import co.edu.unal.gym.aplicacion.ServicioAlumnos;
import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Datos reproducibles para la demostración y el video: un alumno con relación vigente con el coach.
 * Solo actúa si DEMO_ALUMNO_EMAIL y DEMO_ALUMNO_PASSWORD están definidos (ver .env.example); en
 * cualquier otro caso no crea nada. Es idempotente: reiniciar la aplicación no duplica datos.
 * Usa los mismos casos de uso que la API, así que respeta todas las reglas del dominio.
 */
@Component
public class SemillaDemo implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(SemillaDemo.class);

    private final ServicioAutenticacion autenticacion;
    private final ServicioAlumnos alumnos;
    private final PropiedadesGym propiedades;
    private final String nombreAlumno;
    private final String correoAlumno;
    private final String claveAlumno;

    public SemillaDemo(ServicioAutenticacion autenticacion, ServicioAlumnos alumnos, PropiedadesGym propiedades,
            @Value("${gym.demo.alumno.nombre:Alumno de demostración}") String nombreAlumno,
            @Value("${gym.demo.alumno.correo:}") String correoAlumno,
            @Value("${gym.demo.alumno.clave:}") String claveAlumno) {
        this.autenticacion = autenticacion;
        this.alumnos = alumnos;
        this.propiedades = propiedades;
        this.nombreAlumno = nombreAlumno;
        this.correoAlumno = correoAlumno;
        this.claveAlumno = claveAlumno;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        var coach = propiedades.coach();
        if (correoAlumno.isBlank() || claveAlumno.isBlank()) return;
        if (coach == null || !coach.configurado()) {
            LOG.warn("DEMO_ALUMNO_EMAIL está definido pero falta la cuenta de coach: no se crean datos de demostración");
            return;
        }
        var cuentaCoach = autenticacion.asegurarCoach(coach.nombre(), coach.correo(), coach.clave());
        var identidadCoach = new Acceso.Identidad(cuentaCoach.id(), Acceso.Rol.COACH);
        try {
            autenticacion.registrarAlumno(nombreAlumno, correoAlumno, claveAlumno);
        } catch (Fallo yaExiste) {
            if (yaExiste.codigo() != Fallo.Codigo.CONFLICTO) throw yaExiste;
        }
        try {
            alumnos.asignar(identidadCoach, correoAlumno);
            LOG.info("Datos de demostración listos: alumno {} asignado al coach {}", correoAlumno, cuentaCoach.correo());
        } catch (Fallo conflicto) {
            LOG.warn("El alumno de demostración ya tiene otro coach asignado: {}", conflicto.getMessage());
        }
    }
}

