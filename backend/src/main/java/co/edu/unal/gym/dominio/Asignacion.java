package co.edu.unal.gym.dominio;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** Relación vigente que autoriza a un coach sobre un alumno. Cada alumno tiene como máximo una. */
public record Asignacion(UUID alumnoId, UUID coachId, Instant desde) {
    public Asignacion {
        Objects.requireNonNull(alumnoId);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(desde);
        if (alumnoId.equals(coachId)) throw new IllegalArgumentException("Un usuario no puede asignarse a sí mismo");
    }
}

