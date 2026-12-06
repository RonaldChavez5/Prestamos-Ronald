package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.Asignacion;
import co.edu.unal.gym.dominio.Ejercicio;
import co.edu.unal.gym.dominio.Rutina;
import co.edu.unal.gym.dominio.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Fake en memoria de los puertos de acceso, alumnos, ejercicios y rutinas. Replica las garantías que
 * deben cumplir los adaptadores JDBC (correo único, versión atómica, filtrar antes de paginar), por eso
 * las reglas probadas con él valen también con la base de datos (principio de sustitución de Liskov).
 */
final class MemoriaAccesoRutinas implements ServicioAutenticacion.Usuarios, ServicioAlumnos.Repositorio,
        ServicioEjercicios.Repositorio, Acceso {
    static final Clock RELOJ = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC);

    final Map<UUID, Usuario> usuarios = new HashMap<>();
    final Map<UUID, Asignacion> asignaciones = new HashMap<>();
    final Map<UUID, Ejercicio> catalogo = new HashMap<>();
    final Map<UUID, Rutina> rutinas = new HashMap<>();
    /** Simula que otra sesión cambió la rutina entre la lectura y el UPDATE. */
    boolean rechazarCambio;

    // ---------- Usuarios ----------
    public Optional<Usuario> porId(UUID id) { return Optional.ofNullable(usuarios.get(id)); }

    public Optional<Usuario> porCorreo(String correo) {
        return usuarios.values().stream().filter(u -> u.correo().equals(correo)).findFirst();
    }

    public boolean insertar(Usuario usuario) {
        if (porCorreo(usuario.correo()).isPresent()) return false;
        return usuarios.putIfAbsent(usuario.id(), usuario) == null;
    }

    // ---------- Alumnos ----------
    public Optional<Asignacion> asignacionDe(UUID alumnoId) { return Optional.ofNullable(asignaciones.get(alumnoId)); }

    public boolean asignar(Asignacion asignacion) { return asignaciones.putIfAbsent(asignacion.alumnoId(), asignacion) == null; }

    public boolean revocar(UUID alumnoId, UUID coachId) {
        var actual = asignaciones.get(alumnoId);
        return actual != null && actual.coachId().equals(coachId) && asignaciones.remove(alumnoId, actual);
    }

    public List<ServicioAlumnos.AlumnoAsignado> alumnosDe(UUID coachId, int offset, int limite) {
        return asignaciones.values().stream().filter(a -> a.coachId().equals(coachId)).map(this::vista)
                .sorted(Comparator.comparing(ServicioAlumnos.AlumnoAsignado::id)).skip(offset).limit(limite).toList();
    }

    public Optional<ServicioAlumnos.AlumnoAsignado> alumnoDe(UUID coachId, UUID alumnoId) {
        return asignacionDe(alumnoId).filter(a -> a.coachId().equals(coachId)).map(this::vista);
    }

    private ServicioAlumnos.AlumnoAsignado vista(Asignacion asignacion) {
        var usuario = usuarios.get(asignacion.alumnoId());
        return new ServicioAlumnos.AlumnoAsignado(usuario.id(), usuario.nombre(), usuario.correo(), asignacion.desde());
    }

    // ---------- Ejercicios ----------
    public boolean insertar(Ejercicio ejercicio) { return catalogo.putIfAbsent(ejercicio.id(), ejercicio) == null; }

    public Optional<Ejercicio> buscar(UUID id) { return Optional.ofNullable(catalogo.get(id)); }

    public List<Ejercicio> deCoach(UUID coachId, int offset, int limite) {
        return catalogo.values().stream().filter(e -> e.coachId().equals(coachId))
                .sorted(Comparator.comparing(Ejercicio::id)).skip(offset).limit(limite).toList();
    }

    // ---------- Rutinas (objeto aparte: buscar(UUID) chocaría con el repositorio de ejercicios) ----------
    final ServicioRutinas.Repositorio repositorioRutinas = new ServicioRutinas.Repositorio() {
        public Optional<Rutina> buscar(UUID id) { return Optional.ofNullable(rutinas.get(id)); }

        public List<Rutina> listar(UUID alumnoId, int offset, int limite) {
            return rutinas.values().stream().filter(r -> r.alumnoId().equals(alumnoId))
                    .sorted(Comparator.comparing(Rutina::id)).skip(offset).limit(limite).toList();
        }

        public boolean insertar(Rutina rutina) { return rutinas.putIfAbsent(rutina.id(), rutina) == null; }

        public boolean reemplazar(Rutina rutina, long version) {
            var actual = rutinas.get(rutina.id());
            if (rechazarCambio || actual == null || actual.version() != version) return false;
            return rutinas.replace(rutina.id(), actual, rutina);
        }

        public boolean eliminar(UUID id, long version) {
            var actual = rutinas.get(id);
            return actual != null && actual.version() == version && rutinas.remove(id, actual);
        }
    };

    // ---------- Puerto Acceso ----------
    public boolean alumnoAsignado(UUID coachId, UUID alumnoId) {
        var asignacion = asignaciones.get(alumnoId);
        return asignacion != null && asignacion.coachId().equals(coachId);
    }

    public boolean ejercicioDelCoach(UUID coachId, UUID ejercicioId) {
        var ejercicio = catalogo.get(ejercicioId);
        return ejercicio != null && ejercicio.coachId().equals(coachId);
    }

    public boolean ejercicioAsignado(UUID alumnoId, UUID ejercicioId) {
        return rutinas.values().stream().anyMatch(r -> r.alumnoId().equals(alumnoId)
                && alumnoAsignado(r.coachId(), alumnoId) && r.incluye(ejercicioId));
    }

    /** Cifrado falso y determinista; cuenta comparaciones para verificar el hash señuelo del login. */
    static final class ClavesFalsas implements ServicioAutenticacion.Claves {
        int comparaciones;

        public String cifrar(String clave) { return "hash:" + new StringBuilder(clave).reverse(); }

        public boolean coincide(String clave, String hash) {
            comparaciones++;
            return cifrar(clave).equals(hash);
        }
    }

    static ServicioAutenticacion.Tokens tokensFalsos() {
        return usuario -> new ServicioAutenticacion.Token("token-" + usuario.id(), RELOJ.instant().plusSeconds(900));
    }

    static Rutina.EjercicioRutina item(UUID ejercicioId) {
        return new Rutina.EjercicioRutina(UUID.randomUUID(), ejercicioId, new Rutina.Prescripcion(4, 10, 90), "Controlar la bajada");
    }

    static ServicioRutinas.Datos datos(UUID... ejercicios) {
        var items = java.util.Arrays.stream(ejercicios).map(MemoriaAccesoRutinas::item).toList();
        return new ServicioRutinas.Datos("Fuerza tren inferior", "Ganar fuerza",
                java.util.Set.of(Rutina.Dia.LUNES, Rutina.Dia.JUEVES), items);
    }
}

