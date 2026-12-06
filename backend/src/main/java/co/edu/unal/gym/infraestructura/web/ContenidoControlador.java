package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioContenido;
import co.edu.unal.gym.dominio.ContenidoEjercicio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class ContenidoControlador {
    private final ServicioContenido servicio;

    public ContenidoControlador(ServicioContenido servicio) {
        this.servicio = servicio;
    }

    public record Recurso(
            @NotNull ContenidoEjercicio.Tipo tipo,
            @NotNull URI url,
            @NotBlank @Size(max = 200) String descripcion) {
        ContenidoEjercicio.RecursoMultimedia aDominio() {
            return new ContenidoEjercicio.RecursoMultimedia(tipo, url, descripcion);
        }
    }

    public record DatosContenido(
            @NotBlank @Size(max = 100) String nombre,
            @NotBlank @Size(max = 2000) String instrucciones,
            @NotNull @Valid Recurso recurso,
            @NotNull @Min(-1) Long version) { }

    @GetMapping("/api/ejercicios/{ejercicioId}/contenido")
    public ContenidoEjercicio consultar(Acceso.Identidad identidad, @PathVariable UUID ejercicioId) {
        return servicio.consultar(identidad, ejercicioId);
    }

    @PutMapping("/api/ejercicios/{ejercicioId}/contenido")
    public ContenidoEjercicio guardar(Acceso.Identidad identidad, @PathVariable UUID ejercicioId,
            @Valid @RequestBody DatosContenido datos) {
        return servicio.guardar(identidad, ejercicioId, datos.nombre(), datos.instrucciones(),
                datos.recurso().aDominio(), datos.version());
    }
}

