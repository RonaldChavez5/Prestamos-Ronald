package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.ServicioContenido;
import co.edu.unal.gym.dominio.ContenidoEjercicio;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ContenidoJdbc implements ServicioContenido.Repositorio {
    private final JdbcClient jdbc;
    private final ObjectMapper json;

    public ContenidoJdbc(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<ContenidoEjercicio> buscar(UUID ejercicioId) {
        return jdbc.sql("SELECT datos FROM contenido_ejercicios WHERE ejercicio_id = :id")
                .param("id", ejercicioId).query(String.class).optional().map(this::leer);
    }

    @Override
    public boolean guardar(ContenidoEjercicio contenido, long versionEsperada) {
        if (versionEsperada == -1) {
            try {
                return jdbc.sql("INSERT INTO contenido_ejercicios (ejercicio_id, coach_id, version, datos) VALUES (:id, :coach, :version, :datos)")
                        .param("id", contenido.ejercicioId()).param("coach", contenido.coachId())
                        .param("version", contenido.version()).param("datos", escribir(contenido)).update() == 1;
            } catch (DuplicateKeyException e) {
                return false;
            }
        }
        return jdbc.sql("UPDATE contenido_ejercicios SET datos = :datos, version = :version WHERE ejercicio_id = :id AND coach_id = :coach AND version = :anterior")
                .param("datos", escribir(contenido)).param("version", contenido.version())
                .param("id", contenido.ejercicioId()).param("coach", contenido.coachId())
                .param("anterior", versionEsperada).update() == 1;
    }

    private ContenidoEjercicio leer(String datos) {
        try {
            return json.readValue(datos, ContenidoEjercicio.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo leer el contenido", e);
        }
    }

    private String escribir(ContenidoEjercicio contenido) {
        try {
            return json.writeValueAsString(contenido);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("No se pudo guardar el contenido", e);
        }
    }
}

