package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.ServicioAlimentacion;
import co.edu.unal.gym.dominio.PlanAlimentacion;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class PlanesJdbc implements ServicioAlimentacion.Repositorio {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public PlanesJdbc(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<PlanAlimentacion> buscar(UUID id) {
        return jdbc.sql("SELECT datos FROM planes_alimentacion WHERE id = :id")
                .param("id", id).query(String.class).optional().map(this::leer);
    }

    @Override
    public List<PlanAlimentacion> listar(UUID alumnoId, int offset, int limite) {
        return jdbc.sql("SELECT datos FROM planes_alimentacion WHERE alumno_id = :alumno ORDER BY id LIMIT :limite OFFSET :offset")
                .param("alumno", alumnoId).param("limite", limite).param("offset", offset)
                .query(String.class).list().stream().map(this::leer).toList();
    }

    @Override
    public boolean insertar(PlanAlimentacion plan) {
        try {
            return jdbc.sql("INSERT INTO planes_alimentacion (id, coach_id, alumno_id, version, datos) VALUES (:id, :coach, :alumno, :version, :datos)")
                    .param("id", plan.id()).param("coach", plan.coachId()).param("alumno", plan.alumnoId())
                    .param("version", plan.version()).param("datos", escribir(plan)).update() == 1;
        } catch (DuplicateKeyException e) {
            return false;
        }
    }

    @Override
    public boolean reemplazar(PlanAlimentacion plan, long versionEsperada) {
        return jdbc.sql("UPDATE planes_alimentacion SET datos = :datos, version = :version WHERE id = :id AND version = :anterior AND coach_id = :coach AND alumno_id = :alumno")
                .param("datos", escribir(plan)).param("version", plan.version()).param("id", plan.id())
                .param("anterior", versionEsperada).param("coach", plan.coachId()).param("alumno", plan.alumnoId())
                .update() == 1;
    }

    @Override
    public boolean eliminar(UUID id, long versionEsperada) {
        return jdbc.sql("DELETE FROM planes_alimentacion WHERE id = :id AND version = :version")
                .param("id", id).param("version", versionEsperada).update() == 1;
    }

    private PlanAlimentacion leer(String datos) {
        try {
            return json.readValue(datos, PlanAlimentacion.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo leer el plan", e);
        }
    }

    private String escribir(PlanAlimentacion plan) {
        try {
            return json.writeValueAsString(plan);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el plan", e);
        }
    }
}

