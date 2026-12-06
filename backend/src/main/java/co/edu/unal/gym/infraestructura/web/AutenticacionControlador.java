package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import co.edu.unal.gym.dominio.Usuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
public class AutenticacionControlador {
    private final ServicioAutenticacion servicio;
    private final Clock reloj;

    public AutenticacionControlador(ServicioAutenticacion servicio, Clock reloj) {
        this.servicio = servicio;
        this.reloj = reloj;
    }

    public record SolicitudRegistro(
            @NotBlank @Size(max = 80) String nombre,
            @NotBlank @Email @Size(max = 254) String correo,
            @NotBlank @Size(min = 8, max = 72) String clave) { }

    public record SolicitudLogin(@NotBlank @Size(max = 254) String correo, @NotBlank @Size(max = 200) String clave) { }

    public record UsuarioVista(UUID id, String nombre, String correo, Acceso.Rol rol) {
        static UsuarioVista de(Usuario u) {
            return new UsuarioVista(u.id(), u.nombre(), u.correo(), u.rol());
        }
    }

    public record RespuestaToken(String accessToken, String tipo, long expiraEn, UsuarioVista usuario) { }

    /** Registro público: siempre crea un ALUMNO. */
    @PostMapping("/registro")
    public ResponseEntity<UsuarioVista> registrar(@Valid @RequestBody SolicitudRegistro solicitud) {
        var usuario = servicio.registrarAlumno(solicitud.nombre(), solicitud.correo(), solicitud.clave());
        return ResponseEntity.created(URI.create("/api/auth/yo")).body(UsuarioVista.de(usuario));
    }

    @PostMapping("/login")
    public RespuestaToken iniciarSesion(@Valid @RequestBody SolicitudLogin solicitud) {
        var sesion = servicio.iniciarSesion(solicitud.correo(), solicitud.clave());
        long segundos = Math.max(0, Duration.between(reloj.instant(), sesion.token().expira()).toSeconds());
        return new RespuestaToken(sesion.token().valor(), "Bearer", segundos, UsuarioVista.de(sesion.usuario()));
    }

    @GetMapping("/yo")
    public UsuarioVista perfil(Acceso.Identidad identidad) {
        return UsuarioVista.de(servicio.perfil(identidad));
    }
}

