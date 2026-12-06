package co.edu.unal.gym.dominio;

import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Raíz del agregado de rutinas. Conserva identidad, coach y alumno durante toda su vida.
 * Contiene entidades EjercicioRutina (identificadas por UUID) con un value object Prescripcion.
 * El orden de los ejercicios es el orden de la lista.
 */
public record Rutina(UUID id, UUID coachId, UUID alumnoId, String nombre, String objetivo,
        Set<Dia> dias, List<EjercicioRutina> ejercicios, long version) {
    public static final int MAXIMO_EJERCICIOS = 20;

    public Rutina {
        Objects.requireNonNull(id);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(alumnoId);
        if (coachId.equals(alumnoId)) throw new IllegalArgumentException("Coach y alumno deben ser distintos");
        nombre = Validacion.texto(nombre, 100, "nombre");
        objetivo = Validacion.textoOpcional(objetivo, 500, "objetivo");
        Objects.requireNonNull(dias, "dias");
        if (dias.isEmpty()) throw new IllegalArgumentException("dias: al menos un día de entrenamiento");
        dias = Collections.unmodifiableSet(EnumSet.copyOf(dias));
        ejercicios = List.copyOf(Objects.requireNonNull(ejercicios, "ejercicios"));
        if (ejercicios.isEmpty() || ejercicios.size() > MAXIMO_EJERCICIOS) {
            throw new IllegalArgumentException("ejercicios: entre 1 y " + MAXIMO_EJERCICIOS);
        }
        var ids = new HashSet<UUID>();
        var referencias = new HashSet<UUID>();
        for (var ejercicio : ejercicios) {
            if (!ids.add(ejercicio.id())) throw new IllegalArgumentException("ejercicios: identificadores duplicados");
            if (!referencias.add(ejercicio.ejercicioId())) {
                throw new IllegalArgumentException("ejercicios: un ejercicio aparece una sola vez por rutina");
            }
        }
        if (version < 0) throw new IllegalArgumentException("version: no negativa");
    }

    /** Reemplaza el contenido conservando identidad, coach y alumno; incrementa la versión. */
    public Rutina reemplazar(String nombre, String objetivo, Set<Dia> dias, List<EjercicioRutina> ejercicios) {
        return new Rutina(id, coachId, alumnoId, nombre, objetivo, dias, ejercicios, Math.addExact(version, 1));
    }

    public boolean incluye(UUID ejercicioId) {
        return ejercicios.stream().anyMatch(e -> e.ejercicioId().equals(ejercicioId));
    }

    public enum Dia { LUNES, MARTES, MIERCOLES, JUEVES, VIERNES, SABADO, DOMINGO }

    /** Value object: cómo se ejecuta un ejercicio dentro de la rutina. */
    public record Prescripcion(int series, int repeticiones, int descansoSegundos) {
        public Prescripcion {
            Validacion.rango(series, 1, 10, "series");
            Validacion.rango(repeticiones, 1, 100, "repeticiones");
            Validacion.rango(descansoSegundos, 0, 600, "descansoSegundos");
        }
    }

    /** Entidad interna del agregado: referencia un Ejercicio del catálogo del coach. */
    public record EjercicioRutina(UUID id, UUID ejercicioId, Prescripcion prescripcion, String notas) {
        public EjercicioRutina {
            Objects.requireNonNull(id);
            Objects.requireNonNull(ejercicioId, "ejercicioId");
            Objects.requireNonNull(prescripcion);
            notas = Validacion.textoOpcional(notas, 300, "notas");
        }
    }
}

