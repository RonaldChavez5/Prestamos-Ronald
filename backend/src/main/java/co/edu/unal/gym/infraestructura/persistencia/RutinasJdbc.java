package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.ServicioRutinas;
import co.edu.unal.gym.dominio.Rutina;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Persiste el agregado completo: raíz en "rutinas" y entidades internas en "rutina_ejercicios".
 * Reemplazar y eliminar comparan la versión en el mismo UPDATE/DELETE (control optimista atómico).
 */
@Repository
public class RutinasJdbc implements ServicioRutinas.Repositorio {
    private final JdbcClient jdbc;

    public RutinasJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private record Raiz(UUID id, UUID coachId, UUID alumnoId, String nombre, String objetivo, String dias, long version) { }

    @Override
    public Optional<Rutina> buscar(UUID id) {
        return jdbc.sql("SELECT id, coach_id, alumno_id, nombre, objetivo, dias, version FROM rutinas WHERE id = :id")
                .param("id", id).query(this::raiz).optional()
                .map(r -> ensamblar(r, ejerciciosDe(List.of(r.id())).getOrDefault(r.id(), List.of())));
    }

    @Override
    public List<Rutina> listar(UUID alumnoId, int offset, int limite) {
        var raices = jdbc.sql("""
                SELECT id, coach_id, alumno_id, nombre, objetivo, dias, version FROM rutinas
                WHERE alumno_id = :alumno ORDER BY id LIMIT :limite OFFSET :offset""")
                .param("alumno", alumnoId).param("limite", limite).param("offset", offset)
                .query(this::raiz).list();
        if (raices.isEmpty()) return List.of();
        // Una sola consulta para los ejercicios de toda la página (evita N+1).
        var ejercicios = ejerciciosDe(raices.stream().map(Raiz::id).toList());
        return raices.stream().map(r -> ensamblar(r, ejercicios.getOrDefault(r.id(), List.of()))).toList();
    }

    @Override
    @Transactional
    public boolean insertar(Rutina rutina) {
        try {
            jdbc.sql("""
                    INSERT INTO rutinas (id, coach_id, alumno_id, nombre, objetivo, dias, version)
                    VALUES (:id, :coach, :alumno, :nombre, :objetivo, :dias, :version)""")
                    .param("id", rutina.id())
                    .param("coach", rutina.coachId())
                    .param("alumno", rutina.alumnoId())
                    .param("nombre", rutina.nombre())
                    .param("objetivo", rutina.objetivo())
                    .param("dias", dias(rutina.dias()))
                    .param("version", rutina.version())
                    .update();
        } catch (DuplicateKeyException repetida) {
            return false;
        }
        insertarEjercicios(rutina);
        return true;
    }

    @Override
    @Transactional
    public boolean reemplazar(Rutina rutina, long versionEsperada) {
        int filas = jdbc.sql("""
                UPDATE rutinas SET nombre = :nombre, objetivo = :objetivo, dias = :dias, version = :version
                WHERE id = :id AND version = :esperada""")
                .param("nombre", rutina.nombre())
                .param("objetivo", rutina.objetivo())
                .param("dias", dias(rutina.dias()))
                .param("version", rutina.version())
                .param("id", rutina.id())
                .param("esperada", versionEsperada)
                .update();
        if (filas != 1) return false;
        jdbc.sql("DELETE FROM rutina_ejercicios WHERE rutina_id = :id").param("id", rutina.id()).update();
        insertarEjercicios(rutina);
        return true;
    }

    @Override
    @Transactional
    public boolean eliminar(UUID id, long versionEsperada) {
        // ON DELETE CASCADE elimina las entidades internas del agregado.
        return jdbc.sql("DELETE FROM rutinas WHERE id = :id AND version = :esperada")
                .param("id", id).param("esperada", versionEsperada).update() == 1;
    }

    private void insertarEjercicios(Rutina rutina) {
        int orden = 0;
        for (var e : rutina.ejercicios()) {
            jdbc.sql("""
                    INSERT INTO rutina_ejercicios
                        (id, rutina_id, ejercicio_id, orden, series, repeticiones, descanso_segundos, notas)
                    VALUES (:id, :rutina, :ejercicio, :orden, :series, :repeticiones, :descanso, :notas)""")
                    .param("id", e.id())
                    .param("rutina", rutina.id())
                    .param("ejercicio", e.ejercicioId())
                    .param("orden", orden++)
                    .param("series", e.prescripcion().series())
                    .param("repeticiones", e.prescripcion().repeticiones())
                    .param("descanso", e.prescripcion().descansoSegundos())
                    .param("notas", e.notas())
                    .update();
        }
    }

    private Map<UUID, List<Rutina.EjercicioRutina>> ejerciciosDe(List<UUID> rutinas) {
        var resultado = new HashMap<UUID, List<Rutina.EjercicioRutina>>();
        jdbc.sql("""
                SELECT id, rutina_id, ejercicio_id, series, repeticiones, descanso_segundos, notas
                FROM rutina_ejercicios WHERE rutina_id IN (:rutinas) ORDER BY rutina_id, orden""")
                .param("rutinas", rutinas)
                .query(rs -> {
                    var item = new Rutina.EjercicioRutina(Columnas.uuid(rs, "id"), Columnas.uuid(rs, "ejercicio_id"),
                            new Rutina.Prescripcion(rs.getInt("series"), rs.getInt("repeticiones"), rs.getInt("descanso_segundos")),
                            rs.getString("notas"));
                    resultado.computeIfAbsent(Columnas.uuid(rs, "rutina_id"), k -> new ArrayList<>()).add(item);
                });
        return resultado;
    }

    private Raiz raiz(java.sql.ResultSet rs, int fila) throws java.sql.SQLException {
        return new Raiz(Columnas.uuid(rs, "id"), Columnas.uuid(rs, "coach_id"), Columnas.uuid(rs, "alumno_id"),
                rs.getString("nombre"), rs.getString("objetivo"), rs.getString("dias"), rs.getLong("version"));
    }

    private static Rutina ensamblar(Raiz r, List<Rutina.EjercicioRutina> ejercicios) {
        return new Rutina(r.id(), r.coachId(), r.alumnoId(), r.nombre(), r.objetivo(), dias(r.dias()), ejercicios, r.version());
    }

    private static String dias(Set<Rutina.Dia> dias) {
        return dias.stream().map(Enum::name).collect(Collectors.joining(","));
    }

    private static Set<Rutina.Dia> dias(String texto) {
        var dias = EnumSet.noneOf(Rutina.Dia.class);
        Arrays.stream(texto.split(",")).map(String::strip).filter(s -> !s.isEmpty()).map(Rutina.Dia::valueOf).forEach(dias::add);
        return dias;
    }
}

