package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioAlumnos;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Exclusivo del coach (ver ConfiguracionSeguridad). */
@RestController
@RequestMapping("/api/alumnos")
public class AlumnosControlador {
    private final ServicioAlumnos servicio;

    public AlumnosControlador(ServicioAlumnos servicio) {
        this.servicio = servicio;
    }

    public record SolicitudAsignacion(@NotBlank @Email @Size(max = 254) String correo) { }

    @GetMapping
    public List<ServicioAlumnos.AlumnoAsignado> listar(Acceso.Identidad identidad,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        return servicio.listar(identidad, offset, limite);
    }

    /** 201 si se crea la asignación; 200 si el alumno ya era de este coach. */
    @PostMapping("/asignaciones")
    public ResponseEntity<ServicioAlumnos.AlumnoAsignado> asignar(Acceso.Identidad identidad,
            @Valid @RequestBody SolicitudAsignacion solicitud) {
        var resultado = servicio.asignar(identidad, solicitud.correo());
        if (!resultado.nueva()) return ResponseEntity.ok(resultado.alumno());
        return ResponseEntity.created(URI.create("/api/alumnos/" + resultado.alumno().id())).body(resultado.alumno());
    }

    @GetMapping("/{alumnoId}")
    public ServicioAlumnos.AlumnoAsignado consultar(Acceso.Identidad identidad, @PathVariable UUID alumnoId) {
        return servicio.consultar(identidad, alumnoId);
    }

    @DeleteMapping("/{alumnoId}/asignacion")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void revocar(Acceso.Identidad identidad, @PathVariable UUID alumnoId) {
        servicio.revocar(identidad, alumnoId);
    }
}

