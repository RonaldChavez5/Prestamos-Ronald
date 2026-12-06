package co.edu.unal.gym.dominio;

import java.net.URI;
import java.util.Objects;
import java.util.UUID;

public record ContenidoEjercicio(UUID ejercicioId, UUID coachId, String nombre,
        String instrucciones, RecursoMultimedia recurso, long version) {
    public ContenidoEjercicio {
        Objects.requireNonNull(ejercicioId);
        Objects.requireNonNull(coachId);
        nombre = PlanAlimentacion.texto(nombre, 100);
        instrucciones = PlanAlimentacion.texto(instrucciones, 2000);
        Objects.requireNonNull(recurso);
        if (version < 0) throw new IllegalArgumentException("Versión inválida");
    }

    public enum Tipo { IMAGEN, VIDEO }

    public record RecursoMultimedia(Tipo tipo, URI url, String descripcion) {
        public RecursoMultimedia {
            Objects.requireNonNull(tipo);
            Objects.requireNonNull(url);
            descripcion = PlanAlimentacion.texto(descripcion, 200);
            if (!"https".equalsIgnoreCase(url.getScheme()) || url.getHost() == null
                    || url.getRawUserInfo() != null || url.toString().length() > 2048) {
                throw new IllegalArgumentException("URL HTTPS absoluta sin credenciales");
            }
        }
    }
}

