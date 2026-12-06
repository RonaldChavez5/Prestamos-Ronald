package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.ServicioEjercicios;
import co.edu.unal.gym.dominio.Ejercicio;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class EjerciciosJdbc implements ServicioEjercicios.Repositorio {
    private static final RowMapper<Ejercicio> EJERCICIO = (rs, fila) -> new Ejercicio(
            Columnas.uuid(rs, "id"), Columnas.uuid(rs, "coach_id"), rs.getString("nombre"),
            Ejercicio.GrupoMuscular.valueOf(rs.getString("grupo")));

    private final JdbcClient jdbc;

    public EjerciciosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean insertar(Ejercicio ejercicio) {
        try {
            jdbc.sql("INSERT INTO ejercicios (id, coach_id, nombre, grupo) VALUES (:id, :coach, :nombre, :grupo)")
                    .param("id", ejercicio.id())
                    .param("coach", ejercicio.coachId())
                    .param("nombre", ejercicio.nombre())
                    .param("grupo", ejercicio.grupo().name())
                    .update();
            return true;
        } catch (DuplicateKeyException repetido) {
            return false;
        }
    }

    @Override
    public Optional<Ejercicio> buscar(UUID id) {
        return jdbc.sql("SELECT id, coach_id, nombre, grupo FROM ejercicios WHERE id = :id")
                .param("id", id).query(EJERCICIO).optional();
    }

    @Override
    public List<Ejercicio> deCoach(UUID coachId, int offset, int limite) {
        return jdbc.sql("""
                SELECT id, coach_id, nombre, grupo FROM ejercicios
                WHERE coach_id = :coach ORDER BY nombre, id LIMIT :limite OFFSET :offset""")
                .param("coach", coachId).param("limite", limite).param("offset", offset)
                .query(EJERCICIO).list();
    }
}

