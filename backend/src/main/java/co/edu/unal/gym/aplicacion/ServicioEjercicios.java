package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.Ejercicio;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Catálogo de ejercicios de cada coach. Las rutinas los referencian por id. */
public final class ServicioEjercicios {
    public interface Repositorio {
        boolean insertar(Ejercicio ejercicio);
        Optional<Ejercicio> buscar(UUID id);
        List<Ejercicio> deCoach(UUID coachId, int offset, int limite);
    }

    private final Repositorio repositorio;
    private final Acceso acceso;

    public ServicioEjercicios(Repositorio repositorio, Acceso acceso) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.acceso = Objects.requireNonNull(acceso);
    }

    public Ejercicio crear(Acceso.Identidad identidad, String nombre, Ejercicio.GrupoMuscular grupo) {
        var coach = Acceso.coach(identidad);
        var ejercicio = new Ejercicio(UUID.randomUUID(), coach.usuarioId(), nombre, grupo);
        if (!repositorio.insertar(ejercicio)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return ejercicio;
    }

    public List<Ejercicio> listar(Acceso.Identidad identidad, int offset, int limite) {
        var coach = Acceso.coach(identidad);
        Paginacion.validar(offset, limite);
        return repositorio.deCoach(coach.usuarioId(), offset, limite);
    }

    /** El coach consulta los suyos; el alumno, solo los que aparecen en una rutina de su coach vigente. */
    public Ejercicio consultar(Acceso.Identidad identidad, UUID id) {
        Acceso.autenticado(identidad);
        var ejercicio = repositorio.buscar(id).orElseThrow(() -> new Fallo(Fallo.Codigo.NO_ENCONTRADO));
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(ejercicio.coachId().equals(identidad.usuarioId()));
        } else {
            exigir(acceso.alumnoAsignado(ejercicio.coachId(), identidad.usuarioId())
                    && acceso.ejercicioAsignado(identidad.usuarioId(), id));
        }
        return ejercicio;
    }

    private static void exigir(boolean condicion) {
        if (!condicion) throw new Fallo(Fallo.Codigo.PROHIBIDO);
    }
}

