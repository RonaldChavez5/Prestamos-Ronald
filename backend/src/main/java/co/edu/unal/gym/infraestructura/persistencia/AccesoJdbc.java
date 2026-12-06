package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.Acceso;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Adaptador (GoF Adapter) del puerto Acceso sobre las tablas de Seguimiento y Entrenamiento.
 * Lo consumen rutinas, ejercicios, alimentación y contenido. Falla de forma cerrada: cualquier
 * error de base de datos se propaga y la operación no se autoriza.
 */
@Component
public class AccesoJdbc implements Acceso {
    private final JdbcClient jdbc;

    public AccesoJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean alumnoAsignado(UUID coachId, UUID alumnoId) {
        if (coachId == null || alumnoId == null) return false;
        return existe(jdbc.sql("SELECT COUNT(*) FROM asignaciones WHERE coach_id = :coach AND alumno_id = :alumno")
                .param("coach", coachId).param("alumno", alumnoId).query(Long.class).single());
    }

    @Override
    public boolean ejercicioDelCoach(UUID coachId, UUID ejercicioId) {
        if (coachId == null || ejercicioId == null) return false;
        return existe(jdbc.sql("SELECT COUNT(*) FROM ejercicios WHERE id = :ejercicio AND coach_id = :coach")
                .param("ejercicio", ejercicioId).param("coach", coachId).query(Long.class).single());
    }

    /** El ejercicio aparece en alguna rutina del alumno creada por su coach vigente. */
    @Override
    public boolean ejercicioAsignado(UUID alumnoId, UUID ejercicioId) {
        if (alumnoId == null || ejercicioId == null) return false;
        return existe(jdbc.sql("""
                SELECT COUNT(*) FROM rutina_ejercicios re
                JOIN rutinas r ON r.id = re.rutina_id
                JOIN asignaciones a ON a.alumno_id = r.alumno_id AND a.coach_id = r.coach_id
                WHERE r.alumno_id = :alumno AND re.ejercicio_id = :ejercicio""")
                .param("alumno", alumnoId).param("ejercicio", ejercicioId).query(Long.class).single());
    }

    private static boolean existe(Long cantidad) {
        return cantidad != null && cantidad > 0;
    }
}

