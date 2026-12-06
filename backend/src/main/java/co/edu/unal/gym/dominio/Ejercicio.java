package co.edu.unal.gym.dominio;

import java.util.Objects;
import java.util.UUID;

/**
 * Actividad de entrenamiento perteneciente a un coach (contexto Entrenamiento).
 * Su contenido multimedia vive en el agregado ContenidoEjercicio, identificado por el mismo id.
 */
public record Ejercicio(UUID id, UUID coachId, String nombre, GrupoMuscular grupo) {
    public Ejercicio {
        Objects.requireNonNull(id);
        Objects.requireNonNull(coachId);
        nombre = Validacion.texto(nombre, 100, "nombre");
        Objects.requireNonNull(grupo, "grupo");
    }

    public enum GrupoMuscular { PIERNAS, GLUTEOS, ESPALDA, PECHO, HOMBROS, BRAZOS, CORE, CARDIO, CUERPO_COMPLETO }
}

