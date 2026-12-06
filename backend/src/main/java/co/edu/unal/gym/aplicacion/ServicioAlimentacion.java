package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.PlanAlimentacion;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class ServicioAlimentacion {
    public interface Repositorio {
        Optional<PlanAlimentacion> buscar(UUID id);
        List<PlanAlimentacion> listar(UUID alumnoId, int offset, int limite);
        boolean insertar(PlanAlimentacion plan);
        boolean reemplazar(PlanAlimentacion plan, long versionEsperada);
        boolean eliminar(UUID id, long versionEsperada);
    }

    public record Datos(String nombre, LocalDate inicio, LocalDate fin,
            List<PlanAlimentacion.Comida> comidas, String indicaciones) {
        public Datos { comidas = List.copyOf(comidas); }
    }

    private final Repositorio repositorio;
    private final Acceso acceso;

    public ServicioAlimentacion(Repositorio repositorio, Acceso acceso) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.acceso = Objects.requireNonNull(acceso);
    }

    public PlanAlimentacion crear(Acceso.Identidad identidad, UUID alumnoId, Datos datos) {
        var coach = Acceso.coach(identidad);
        exigir(acceso.alumnoAsignado(coach.usuarioId(), alumnoId));
        var plan = construir(UUID.randomUUID(), coach.usuarioId(), alumnoId, datos, 0);
        if (!repositorio.insertar(plan)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return plan;
    }

    public PlanAlimentacion consultar(Acceso.Identidad identidad, UUID id) {
        Acceso.autenticado(identidad);
        var plan = repositorio.buscar(id).orElseThrow(() -> new Fallo(Fallo.Codigo.NO_ENCONTRADO));
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(plan.coachId().equals(identidad.usuarioId())
                    && acceso.alumnoAsignado(identidad.usuarioId(), plan.alumnoId()));
        } else {
            exigir(plan.alumnoId().equals(identidad.usuarioId())
                    && acceso.alumnoAsignado(plan.coachId(), identidad.usuarioId()));
        }
        return plan;
    }

    public List<PlanAlimentacion> listar(Acceso.Identidad identidad, UUID alumnoId, int offset, int limite) {
        Acceso.autenticado(identidad);
        if (offset < 0 || limite < 1 || limite > 50) throw new IllegalArgumentException("Paginación inválida");
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(acceso.alumnoAsignado(identidad.usuarioId(), alumnoId));
        } else {
            exigir(identidad.usuarioId().equals(alumnoId));
        }
        return repositorio.listar(alumnoId, offset, limite).stream()
                .filter(p -> acceso.alumnoAsignado(p.coachId(), p.alumnoId()))
                .filter(p -> identidad.rol() == Acceso.Rol.ALUMNO || p.coachId().equals(identidad.usuarioId()))
                .toList();
    }

    public PlanAlimentacion actualizar(Acceso.Identidad identidad, UUID id, long version, Datos datos) {
        Acceso.coach(identidad);
        var actual = consultar(identidad, id);
        if (actual.version() != version) throw new Fallo(Fallo.Codigo.CONFLICTO);
        var nuevo = construir(id, actual.coachId(), actual.alumnoId(), datos, Math.addExact(version, 1));
        if (!repositorio.reemplazar(nuevo, version)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return nuevo;
    }

    public void eliminar(Acceso.Identidad identidad, UUID id, long version) {
        Acceso.coach(identidad);
        var actual = consultar(identidad, id);
        if (actual.version() != version || !repositorio.eliminar(id, version)) {
            throw new Fallo(Fallo.Codigo.CONFLICTO);
        }
    }

    private PlanAlimentacion construir(UUID id, UUID coachId, UUID alumnoId, Datos datos, long version) {
        var builder = new PlanAlimentacion.Builder(id, coachId, alumnoId)
                .nombre(datos.nombre()).vigencia(datos.inicio(), datos.fin())
                .indicaciones(datos.indicaciones()).version(version);
        datos.comidas().forEach(builder::comida);
        return builder.build();
    }

    private static void exigir(boolean condicion) {
        if (!condicion) throw new Fallo(Fallo.Codigo.PROHIBIDO);
    }
}

