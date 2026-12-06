package co.edu.unal.gym.infraestructura.configuracion;

import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Configuración leída de variables de entorno (ver application.properties y .env.example). */
@ConfigurationProperties(prefix = "gym")
public record PropiedadesGym(Jwt jwt, Cors cors, Coach coach) {

    public record Jwt(String secreto, Duration duracion, String emisor) { }

    public record Cors(List<String> origenes) { }

    public record Coach(String nombre, String correo, String clave) {
        public boolean configurado() {
            return correo != null && !correo.isBlank() && clave != null && !clave.isBlank();
        }
    }
}

