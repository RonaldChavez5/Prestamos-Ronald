package co.edu.unal.gym.aplicacion;

import java.util.Objects;
import java.util.UUID;

public interface Acceso {
    boolean alumnoAsignado(UUID coachId, UUID alumnoId);
    boolean ejercicioDelCoach(UUID coachId, UUID ejercicioId);
    boolean ejercicioAsignado(UUID alumnoId, UUID ejercicioId);

    enum Rol { COACH, ALUMNO }

    record Identidad(UUID usuarioId, Rol rol) {
        public Identidad {
            Objects.requireNonNull(usuarioId);
            Objects.requireNonNull(rol);
        }
    }

    static Identidad autenticado(Identidad identidad) {
        if (identidad == null) throw new Fallo(Fallo.Codigo.NO_AUTENTICADO);
        return identidad;
    }

    static Identidad coach(Identidad identidad) {
        autenticado(identidad);
        if (identidad.rol() != Rol.COACH) throw new Fallo(Fallo.Codigo.PROHIBIDO);
        return identidad;
    }
}

