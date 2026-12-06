package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.Rutina;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * CRUD de rutinas. Sigue las mismas reglas que ServicioAlimentacion: identidad del token,
 * relación vigente coach–alumno en cada operación y control optimista de versión.
 */
public final class ServicioRutinas {
    public interface Repositorio {
        Optional<Rutina> buscar(UUID id);
        /** Filtra por alumno antes de paginar, con orden estable por id. */
        List<Rutina> listar(UUID alumnoId, int offset, int limite);
        boolean insertar(Rutina rutina);
        /** Reemplaza de forma atómica solo si la versión almacenada coincide. */
        boolean reemplazar(Rutina rutina, long versionEsperada);
        boolean eliminar(UUID id, long versionEsperada);
    }

    public record Datos(String nombre, String objetivo, Set<Rutina.Dia> dias, List<Rutina.EjercicioRutina> ejercicios) {
        public Datos {
            dias = Set.copyOf(Objects.requireNonNull(dias, "dias"));
            ejercicios = List.copyOf(Objects.requireNonNull(ejercicios, "ejercicios"));
        }
    }

    private final Repositorio repositorio;
    private final Acceso acceso;

    public ServicioRutinas(Repositorio repositorio, Acceso acceso) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.acceso = Objects.requireNonNull(acceso);
    }

    public Rutina crear(Acceso.Identidad identidad, UUID alumnoId, Datos datos) {
        var coach = Acceso.coach(identidad);
        exigir(acceso.alumnoAsignado(coach.usuarioId(), alumnoId));
        var rutina = new Rutina(UUID.randomUUID(), coach.usuarioId(), alumnoId, datos.nombre(), datos.objetivo(),
                datos.dias(), datos.ejercicios(), 0);
        exigirEjerciciosDelCoach(coach.usuarioId(), rutina);
        if (!repositorio.insertar(rutina)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return rutina;
    }

    public Rutina consultar(Acceso.Identidad identidad, UUID id) {
        Acceso.autenticado(identidad);
        var rutina = repositorio.buscar(id).orElseThrow(() -> new Fallo(Fallo.Codigo.NO_ENCONTRADO));
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(rutina.coachId().equals(identidad.usuarioId())
                    && acceso.alumnoAsignado(identidad.usuarioId(), rutina.alumnoId()));
        } else {
            exigir(rutina.alumnoId().equals(identidad.usuarioId())
                    && acceso.alumnoAsignado(rutina.coachId(), identidad.usuarioId()));
        }
        return rutina;
    }

    public List<Rutina> listar(Acceso.Identidad identidad, UUID alumnoId, int offset, int limite) {
        Acceso.autenticado(identidad);
        Paginacion.validar(offset, limite);
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(acceso.alumnoAsignado(identidad.usuarioId(), alumnoId));
        } else {
            exigir(identidad.usuarioId().equals(alumnoId));
        }
        return repositorio.listar(alumnoId, offset, limite).stream()
                .filter(r -> acceso.alumnoAsignado(r.coachId(), r.alumnoId()))
                .filter(r -> identidad.rol() == Acceso.Rol.ALUMNO || r.coachId().equals(identidad.usuarioId()))
                .toList();
    }

    /** Operación exclusiva del alumno: sus propias rutinas. */
    public List<Rutina> listarMias(Acceso.Identidad identidad, int offset, int limite) {
        Acceso.autenticado(identidad);
        if (identidad.rol() != Acceso.Rol.ALUMNO) throw new Fallo(Fallo.Codigo.PROHIBIDO);
        return listar(identidad, identidad.usuarioId(), offset, limite);
    }

    public Rutina actualizar(Acceso.Identidad identidad, UUID id, long version, Datos datos) {
        var coach = Acceso.coach(identidad);
        var actual = consultar(identidad, id);
        if (actual.version() != version) throw new Fallo(Fallo.Codigo.CONFLICTO);
        var nueva = actual.reemplazar(datos.nombre(), datos.objetivo(), datos.dias(), datos.ejercicios());
        exigirEjerciciosDelCoach(coach.usuarioId(), nueva);
        if (!repositorio.reemplazar(nueva, version)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return nueva;
    }

    public void eliminar(Acceso.Identidad identidad, UUID id, long version) {
        Acceso.coach(identidad);
        var actual = consultar(identidad, id);
        if (actual.version() != version || !repositorio.eliminar(id, version)) {
            throw new Fallo(Fallo.Codigo.CONFLICTO);
        }
    }

    private void exigirEjerciciosDelCoach(UUID coachId, Rutina rutina) {
        for (var ejercicio : rutina.ejercicios()) {
            exigir(acceso.ejercicioDelCoach(coachId, ejercicio.ejercicioId()));
        }
    }

    private static void exigir(boolean condicion) {
        if (!condicion) throw new Fallo(Fallo.Codigo.PROHIBIDO);
    }
}

