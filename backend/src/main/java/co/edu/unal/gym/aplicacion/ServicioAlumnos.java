package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.Asignacion;
import co.edu.unal.gym.dominio.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Contexto Seguimiento: relación coach–alumno. Un coach solo ve a sus alumnos asignados. */
public final class ServicioAlumnos {
    public interface Repositorio {
        Optional<Usuario> porCorreo(String correoNormalizado);
        Optional<Asignacion> asignacionDe(UUID alumnoId);
        /** Inserta solo si el alumno no tiene asignación; false si ya tenía una. */
        boolean asignar(Asignacion asignacion);
        /** Elimina la asignación solo si pertenece a ese coach. */
        boolean revocar(UUID alumnoId, UUID coachId);
        List<AlumnoAsignado> alumnosDe(UUID coachId, int offset, int limite);
        Optional<AlumnoAsignado> alumnoDe(UUID coachId, UUID alumnoId);
    }

    public record AlumnoAsignado(UUID id, String nombre, String correo, Instant desde) { }

    public record Resultado(AlumnoAsignado alumno, boolean nueva) { }

    private final Repositorio repositorio;
    private final Clock reloj;

    public ServicioAlumnos(Repositorio repositorio, Clock reloj) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.reloj = Objects.requireNonNull(reloj);
    }

    /** Vincula a un alumno registrado y sin coach. Repetir la asignación propia es idempotente. */
    public Resultado asignar(Acceso.Identidad identidad, String correo) {
        var coach = Acceso.coach(identidad);
        var alumno = repositorio.porCorreo(Usuario.normalizarCorreo(correo))
                .filter(u -> u.rol() == Acceso.Rol.ALUMNO)
                .orElseThrow(() -> new Fallo(Fallo.Codigo.NO_ENCONTRADO, "No existe un alumno con ese correo"));
        var nueva = new Asignacion(alumno.id(), coach.usuarioId(), reloj.instant());
        if (repositorio.asignar(nueva)) {
            return new Resultado(new AlumnoAsignado(alumno.id(), alumno.nombre(), alumno.correo(), nueva.desde()), true);
        }
        var actual = repositorio.asignacionDe(alumno.id());
        if (actual.isPresent() && actual.get().coachId().equals(coach.usuarioId())) {
            var existente = new AlumnoAsignado(alumno.id(), alumno.nombre(), alumno.correo(), actual.get().desde());
            return new Resultado(existente, false);
        }
        throw new Fallo(Fallo.Codigo.CONFLICTO, "El alumno ya tiene un coach asignado");
    }

    public List<AlumnoAsignado> listar(Acceso.Identidad identidad, int offset, int limite) {
        var coach = Acceso.coach(identidad);
        Paginacion.validar(offset, limite);
        return repositorio.alumnosDe(coach.usuarioId(), offset, limite);
    }

    /** Un alumno ajeno o inexistente responde 403 para no revelar si existe. */
    public AlumnoAsignado consultar(Acceso.Identidad identidad, UUID alumnoId) {
        var coach = Acceso.coach(identidad);
        return repositorio.alumnoDe(coach.usuarioId(), alumnoId)
                .orElseThrow(() -> new Fallo(Fallo.Codigo.PROHIBIDO));
    }

    public void revocar(Acceso.Identidad identidad, UUID alumnoId) {
        var coach = Acceso.coach(identidad);
        if (!repositorio.revocar(alumnoId, coach.usuarioId())) throw new Fallo(Fallo.Codigo.PROHIBIDO);
    }
}

