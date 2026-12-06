package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioEjercicios;
import co.edu.unal.gym.dominio.Ejercicio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Catálogo de ejercicios del coach. El contenido multimedia (/api/ejercicios/{id}/contenido)
 * lo expone el módulo de contenido con el mismo identificador.
 */
@RestController
@RequestMapping("/api/ejercicios")
public class EjerciciosControlador {
    private final ServicioEjercicios servicio;

    public EjerciciosControlador(ServicioEjercicios servicio) {
        this.servicio = servicio;
    }

    public record SolicitudEjercicio(@NotBlank @Size(max = 100) String nombre, @NotNull Ejercicio.GrupoMuscular grupo) { }

    @PostMapping
    public ResponseEntity<Ejercicio> crear(Acceso.Identidad identidad, @Valid @RequestBody SolicitudEjercicio solicitud) {
        var ejercicio = servicio.crear(identidad, solicitud.nombre(), solicitud.grupo());
        return ResponseEntity.created(URI.create("/api/ejercicios/" + ejercicio.id())).body(ejercicio);
    }

    @GetMapping
    public List<Ejercicio> listar(Acceso.Identidad identidad,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        return servicio.listar(identidad, offset, limite);
    }

    @GetMapping("/{ejercicioId}")
    public Ejercicio consultar(Acceso.Identidad identidad, @PathVariable UUID ejercicioId) {
        return servicio.consultar(identidad, ejercicioId);
    }
}

