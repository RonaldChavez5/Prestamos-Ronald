package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioRutinas;
import co.edu.unal.gym.dominio.Rutina;
import co.edu.unal.gym.dominio.Rutina.Dia;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Rutas de rutinas. Coach: crear, listar por alumno, consultar, reemplazar y eliminar.
 * Alumno: consultar las propias (/api/alumno/rutinas es exclusivo del rol ALUMNO).
 */
@RestController
public class RutinasControlador {
    private final ServicioRutinas servicio;

    public RutinasControlador(ServicioRutinas servicio) {
        this.servicio = servicio;
    }

    public record ItemRutina(
            UUID id,
            @NotNull UUID ejercicioId,
            @NotNull @Min(1) @Max(10) Integer series,
            @NotNull @Min(1) @Max(100) Integer repeticiones,
            @NotNull @Min(0) @Max(600) Integer descansoSegundos,
            @Size(max = 300) String notas) {

        Rutina.EjercicioRutina aDominio() {
            return new Rutina.EjercicioRutina(id != null ? id : UUID.randomUUID(), ejercicioId,
                    new Rutina.Prescripcion(series, repeticiones, descansoSegundos), notas);
        }
    }

    public record DatosRutina(
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 500) String objetivo,
            @NotEmpty @Size(max = 7) Set<@NotNull Dia> dias,
            @NotEmpty @Size(max = 20) List<@Valid @NotNull ItemRutina> ejercicios) {

        ServicioRutinas.Datos aDominio() {
            return new ServicioRutinas.Datos(nombre, objetivo, dias, items(ejercicios));
        }
    }

    public record EdicionRutina(
            @NotBlank @Size(max = 100) String nombre,
            @Size(max = 500) String objetivo,
            @NotEmpty @Size(max = 7) Set<@NotNull Dia> dias,
            @NotEmpty @Size(max = 20) List<@Valid @NotNull ItemRutina> ejercicios,
            @NotNull @PositiveOrZero Long version) {

        ServicioRutinas.Datos aDominio() {
            return new ServicioRutinas.Datos(nombre, objetivo, dias, items(ejercicios));
        }
    }

    public record ItemVista(UUID id, UUID ejercicioId, int orden, int series, int repeticiones, int descansoSegundos, String notas) { }

    public record RutinaVista(UUID id, UUID coachId, UUID alumnoId, String nombre, String objetivo,
            Set<Rutina.Dia> dias, List<ItemVista> ejercicios, long version) {
        static RutinaVista de(Rutina r) {
            var items = new ArrayList<ItemVista>();
            for (int i = 0; i < r.ejercicios().size(); i++) {
                var e = r.ejercicios().get(i);
                items.add(new ItemVista(e.id(), e.ejercicioId(), i + 1, e.prescripcion().series(),
                        e.prescripcion().repeticiones(), e.prescripcion().descansoSegundos(), e.notas()));
            }
            return new RutinaVista(r.id(), r.coachId(), r.alumnoId(), r.nombre(), r.objetivo(), r.dias(), items, r.version());
        }
    }

    private static List<Rutina.EjercicioRutina> items(List<ItemRutina> items) {
        return items.stream().map(ItemRutina::aDominio).toList();
    }

    @PostMapping("/api/alumnos/{alumnoId}/rutinas")
    public ResponseEntity<RutinaVista> crear(Acceso.Identidad identidad, @PathVariable UUID alumnoId,
            @Valid @RequestBody DatosRutina datos) {
        var rutina = servicio.crear(identidad, alumnoId, datos.aDominio());
        return ResponseEntity.created(URI.create("/api/rutinas/" + rutina.id())).body(RutinaVista.de(rutina));
    }

    @GetMapping("/api/alumnos/{alumnoId}/rutinas")
    public List<RutinaVista> listarDeAlumno(Acceso.Identidad identidad, @PathVariable UUID alumnoId,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        return servicio.listar(identidad, alumnoId, offset, limite).stream().map(RutinaVista::de).toList();
    }

    @GetMapping("/api/alumno/rutinas")
    public List<RutinaVista> listarMias(Acceso.Identidad identidad,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        return servicio.listarMias(identidad, offset, limite).stream().map(RutinaVista::de).toList();
    }

    @GetMapping("/api/rutinas/{rutinaId}")
    public RutinaVista consultar(Acceso.Identidad identidad, @PathVariable UUID rutinaId) {
        return RutinaVista.de(servicio.consultar(identidad, rutinaId));
    }

    @PutMapping("/api/rutinas/{rutinaId}")
    public RutinaVista actualizar(Acceso.Identidad identidad, @PathVariable UUID rutinaId,
            @Valid @RequestBody EdicionRutina edicion) {
        return RutinaVista.de(servicio.actualizar(identidad, rutinaId, edicion.version(), edicion.aDominio()));
    }

    @DeleteMapping("/api/rutinas/{rutinaId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(Acceso.Identidad identidad, @PathVariable UUID rutinaId,
            @RequestParam @PositiveOrZero long version) {
        servicio.eliminar(identidad, rutinaId, version);
    }
}

