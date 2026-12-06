package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.ContenidoEjercicio;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

public final class ServicioContenido {
    public interface Repositorio {
        Optional<ContenidoEjercicio> buscar(UUID ejercicioId);
        boolean guardar(ContenidoEjercicio contenido, long versionEsperada);
    }

    private final Repositorio repositorio;
    private final Acceso acceso;

    public ServicioContenido(Repositorio repositorio, Acceso acceso) {
        this.repositorio = Objects.requireNonNull(repositorio);
        this.acceso = Objects.requireNonNull(acceso);
    }

    public ContenidoEjercicio guardar(Acceso.Identidad identidad, UUID ejercicioId,
            String nombre, String instrucciones, ContenidoEjercicio.RecursoMultimedia recurso, long version) {
        var coach = Acceso.coach(identidad);
        exigir(acceso.ejercicioDelCoach(coach.usuarioId(), ejercicioId));
        var actual = repositorio.buscar(ejercicioId);
        actual.ifPresent(c -> exigir(c.coachId().equals(coach.usuarioId())));
        long anterior = actual.map(ContenidoEjercicio::version).orElse(-1L);
        if (anterior != version) throw new Fallo(Fallo.Codigo.CONFLICTO);
        var contenido = new ContenidoEjercicio(ejercicioId, coach.usuarioId(), nombre,
                instrucciones, recurso, Math.addExact(version, 1));
        if (!repositorio.guardar(contenido, version)) throw new Fallo(Fallo.Codigo.CONFLICTO);
        return contenido;
    }

    public ContenidoEjercicio consultar(Acceso.Identidad identidad, UUID ejercicioId) {
        Acceso.autenticado(identidad);
        var contenido = repositorio.buscar(ejercicioId)
                .orElseThrow(() -> new Fallo(Fallo.Codigo.NO_ENCONTRADO));
        if (identidad.rol() == Acceso.Rol.COACH) {
            exigir(contenido.coachId().equals(identidad.usuarioId())
                    && acceso.ejercicioDelCoach(identidad.usuarioId(), ejercicioId));
        } else {
            exigir(acceso.alumnoAsignado(contenido.coachId(), identidad.usuarioId())
                    && acceso.ejercicioAsignado(identidad.usuarioId(), ejercicioId));
        }
        return contenido;
    }

    private static void exigir(boolean condicion) {
        if (!condicion) throw new Fallo(Fallo.Codigo.PROHIBIDO);
    }
}

