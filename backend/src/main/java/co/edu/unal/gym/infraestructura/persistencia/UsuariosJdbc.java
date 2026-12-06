package co.edu.unal.gym.infraestructura.persistencia;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioAlumnos;
import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import co.edu.unal.gym.dominio.Asignacion;
import co.edu.unal.gym.dominio.Usuario;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** Persistencia de usuarios y asignaciones coach–alumno. */
@Repository
public class UsuariosJdbc implements ServicioAutenticacion.Usuarios, ServicioAlumnos.Repositorio {
    private static final String COLUMNAS_USUARIO = "id, nombre, correo, hash_clave, rol, creado";

    private static final RowMapper<Usuario> USUARIO = (rs, fila) -> new Usuario(
            Columnas.uuid(rs, "id"), rs.getString("nombre"), rs.getString("correo"), rs.getString("hash_clave"),
            Acceso.Rol.valueOf(rs.getString("rol")), Columnas.instante(rs, "creado"));

    private static final RowMapper<ServicioAlumnos.AlumnoAsignado> ALUMNO = (rs, fila) -> new ServicioAlumnos.AlumnoAsignado(
            Columnas.uuid(rs, "id"), rs.getString("nombre"), rs.getString("correo"), Columnas.instante(rs, "desde"));

    private final JdbcClient jdbc;

    public UsuariosJdbc(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<Usuario> porId(UUID id) {
        return jdbc.sql("SELECT " + COLUMNAS_USUARIO + " FROM usuarios WHERE id = :id")
                .param("id", id).query(USUARIO).optional();
    }

    @Override
    public Optional<Usuario> porCorreo(String correoNormalizado) {
        return jdbc.sql("SELECT " + COLUMNAS_USUARIO + " FROM usuarios WHERE correo = :correo")
                .param("correo", correoNormalizado).query(USUARIO).optional();
    }

    @Override
    public boolean insertar(Usuario usuario) {
        try {
            jdbc.sql("INSERT INTO usuarios (" + COLUMNAS_USUARIO + ") VALUES (:id, :nombre, :correo, :hash, :rol, :creado)")
                    .param("id", usuario.id())
                    .param("nombre", usuario.nombre())
                    .param("correo", usuario.correo())
                    .param("hash", usuario.hashClave())
                    .param("rol", usuario.rol().name())
                    .param("creado", Columnas.fecha(usuario.creado()))
                    .update();
            return true;
        } catch (DuplicateKeyException correoRepetido) {
            return false;
        }
    }

    @Override
    public Optional<Asignacion> asignacionDe(UUID alumnoId) {
        return jdbc.sql("SELECT alumno_id, coach_id, desde FROM asignaciones WHERE alumno_id = :alumno")
                .param("alumno", alumnoId)
                .query((rs, fila) -> new Asignacion(Columnas.uuid(rs, "alumno_id"), Columnas.uuid(rs, "coach_id"),
                        Columnas.instante(rs, "desde")))
                .optional();
    }

    @Override
    public boolean asignar(Asignacion asignacion) {
        try {
            jdbc.sql("INSERT INTO asignaciones (alumno_id, coach_id, desde) VALUES (:alumno, :coach, :desde)")
                    .param("alumno", asignacion.alumnoId())
                    .param("coach", asignacion.coachId())
                    .param("desde", Columnas.fecha(asignacion.desde()))
                    .update();
            return true;
        } catch (DuplicateKeyException yaAsignado) {
            return false;
        }
    }

    @Override
    public boolean revocar(UUID alumnoId, UUID coachId) {
        return jdbc.sql("DELETE FROM asignaciones WHERE alumno_id = :alumno AND coach_id = :coach")
                .param("alumno", alumnoId).param("coach", coachId).update() == 1;
    }

    @Override
    public List<ServicioAlumnos.AlumnoAsignado> alumnosDe(UUID coachId, int offset, int limite) {
        return jdbc.sql("""
                SELECT u.id, u.nombre, u.correo, a.desde
                FROM asignaciones a JOIN usuarios u ON u.id = a.alumno_id
                WHERE a.coach_id = :coach
                ORDER BY u.nombre, u.id
                LIMIT :limite OFFSET :offset""")
                .param("coach", coachId).param("limite", limite).param("offset", offset)
                .query(ALUMNO).list();
    }

    @Override
    public Optional<ServicioAlumnos.AlumnoAsignado> alumnoDe(UUID coachId, UUID alumnoId) {
        return jdbc.sql("""
                SELECT u.id, u.nombre, u.correo, a.desde
                FROM asignaciones a JOIN usuarios u ON u.id = a.alumno_id
                WHERE a.coach_id = :coach AND a.alumno_id = :alumno""")
                .param("coach", coachId).param("alumno", alumnoId)
                .query(ALUMNO).optional();
    }
}

