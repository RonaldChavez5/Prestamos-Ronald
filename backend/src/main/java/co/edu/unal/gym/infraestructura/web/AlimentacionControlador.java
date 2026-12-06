package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.Fallo;
import co.edu.unal.gym.aplicacion.ServicioAlimentacion;
import co.edu.unal.gym.dominio.PlanAlimentacion;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
public class AlimentacionControlador {
    private final ServicioAlimentacion servicio;

    public AlimentacionControlador(ServicioAlimentacion servicio) {
        this.servicio = servicio;
    }

    public record Porcion(
            @NotBlank @Size(max = 120) String alimento,
            @NotNull @DecimalMin(value = "0", inclusive = false) @DecimalMax("10000") BigDecimal cantidad,
            @NotNull PlanAlimentacion.Unidad unidad) {
        PlanAlimentacion.Porcion aDominio() {
            return new PlanAlimentacion.Porcion(alimento, cantidad, unidad);
        }
    }

    public record Comida(
            @NotNull UUID id,
            @NotBlank @Size(max = 80) String nombre,
            @NotNull LocalTime hora,
            @NotNull @Size(min = 1, max = 20) List<@NotNull @Valid Porcion> porciones) {
        PlanAlimentacion.Comida aDominio() {
            return new PlanAlimentacion.Comida(id, nombre, hora,
                    porciones.stream().map(Porcion::aDominio).toList());
        }
    }

    public record DatosPlan(
            @NotBlank @Size(max = 100) String nombre,
            @NotNull LocalDate inicio,
            @NotNull LocalDate fin,
            @NotNull @Size(min = 1, max = 8) List<@NotNull @Valid Comida> comidas,
            @NotNull @Size(max = 2000) String indicaciones) {
        ServicioAlimentacion.Datos aDominio() {
            return new ServicioAlimentacion.Datos(nombre, inicio, fin,
                    comidas.stream().map(Comida::aDominio).toList(), indicaciones);
        }
    }

    public record EdicionPlan(
            @NotBlank @Size(max = 100) String nombre,
            @NotNull LocalDate inicio,
            @NotNull LocalDate fin,
            @NotNull @Size(min = 1, max = 8) List<@NotNull @Valid Comida> comidas,
            @NotNull @Size(max = 2000) String indicaciones,
            @NotNull @PositiveOrZero Long version) {
        ServicioAlimentacion.Datos aDominio() {
            return new ServicioAlimentacion.Datos(nombre, inicio, fin,
                    comidas.stream().map(Comida::aDominio).toList(), indicaciones);
        }
    }

    @PostMapping("/api/alumnos/{alumnoId}/planes")
    public ResponseEntity<PlanAlimentacion> crear(Acceso.Identidad identidad, @PathVariable UUID alumnoId,
            @Valid @RequestBody DatosPlan datos) {
        var plan = servicio.crear(identidad, alumnoId, datos.aDominio());
        return ResponseEntity.created(URI.create("/api/planes/" + plan.id())).body(plan);
    }

    @GetMapping("/api/alumnos/{alumnoId}/planes")
    public List<PlanAlimentacion> listar(Acceso.Identidad identidad, @PathVariable UUID alumnoId,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        Acceso.coach(identidad);
        return servicio.listar(identidad, alumnoId, offset, limite);
    }

    @GetMapping("/api/alumno/planes")
    public List<PlanAlimentacion> listarMios(Acceso.Identidad identidad,
            @RequestParam(defaultValue = "0") @Min(0) int offset,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limite) {
        Acceso.autenticado(identidad);
        if (identidad.rol() != Acceso.Rol.ALUMNO) throw new Fallo(Fallo.Codigo.PROHIBIDO);
        return servicio.listar(identidad, identidad.usuarioId(), offset, limite);
    }

    @GetMapping("/api/planes/{planId}")
    public PlanAlimentacion consultar(Acceso.Identidad identidad, @PathVariable UUID planId) {
        return servicio.consultar(identidad, planId);
    }

    @PutMapping("/api/planes/{planId}")
    public PlanAlimentacion actualizar(Acceso.Identidad identidad, @PathVariable UUID planId,
            @Valid @RequestBody EdicionPlan datos) {
        return servicio.actualizar(identidad, planId, datos.version(), datos.aDominio());
    }

    @DeleteMapping("/api/planes/{planId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void eliminar(Acceso.Identidad identidad, @PathVariable UUID planId,
            @RequestParam @PositiveOrZero long version) {
        servicio.eliminar(identidad, planId, version);
    }
}

