package co.edu.unal.gym.aplicacion;

import co.edu.unal.gym.dominio.Usuario;
import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Casos de uso de identidad: registro público de alumnos, cuenta controlada de coach e inicio de sesión. */
public final class ServicioAutenticacion {
    public interface Usuarios {
        Optional<Usuario> porId(UUID id);
        Optional<Usuario> porCorreo(String correoNormalizado);
        /** Devuelve false si el correo ya existe; la unicidad la garantiza la persistencia. */
        boolean insertar(Usuario usuario);
    }

    public interface Claves {
        String cifrar(String clave);
        boolean coincide(String clave, String hash);
    }

    public interface Tokens {
        Token emitir(Usuario usuario);
    }

    public record Token(String valor, Instant expira) {
        public Token {
            Objects.requireNonNull(valor);
            Objects.requireNonNull(expira);
        }
    }

    public record Sesion(Usuario usuario, Token token) { }

    private static final String CREDENCIALES_INVALIDAS = "Credenciales inválidas";

    private final Usuarios usuarios;
    private final Claves claves;
    private final Tokens tokens;
    private final Clock reloj;
    /** Hash de una clave aleatoria: iguala el tiempo de respuesta cuando el correo no existe. */
    private final String hashSenuelo;

    public ServicioAutenticacion(Usuarios usuarios, Claves claves, Tokens tokens, Clock reloj) {
        this.usuarios = Objects.requireNonNull(usuarios);
        this.claves = Objects.requireNonNull(claves);
        this.tokens = Objects.requireNonNull(tokens);
        this.reloj = Objects.requireNonNull(reloj);
        this.hashSenuelo = claves.cifrar(UUID.randomUUID().toString());
    }

    /** El registro público solo crea alumnos; el rol nunca se toma de la petición. */
    public Usuario registrarAlumno(String nombre, String correo, String clave) {
        return registrar(nombre, correo, clave, Acceso.Rol.ALUMNO);
    }

    /** Prepara la cuenta de coach de la demostración de forma idempotente. */
    public Usuario asegurarCoach(String nombre, String correo, String clave) {
        var existente = usuarios.porCorreo(Usuario.normalizarCorreo(correo));
        if (existente.isPresent()) {
            if (existente.get().rol() != Acceso.Rol.COACH) {
                throw new IllegalStateException("El correo configurado para el coach pertenece a un alumno");
            }
            return existente.get();
        }
        return registrar(nombre, correo, clave, Acceso.Rol.COACH);
    }

    public Sesion iniciarSesion(String correo, String clave) {
        if (correo == null || clave == null) throw new Fallo(Fallo.Codigo.NO_AUTENTICADO, CREDENCIALES_INVALIDAS);
        Optional<Usuario> usuario;
        try {
            usuario = usuarios.porCorreo(Usuario.normalizarCorreo(correo));
        } catch (IllegalArgumentException correoMalFormado) {
            usuario = Optional.empty();
        }
        // Se compara siempre contra un hash para no revelar por tiempo si el correo existe.
        boolean valida = claves.coincide(clave, usuario.map(Usuario::hashClave).orElse(hashSenuelo));
        if (usuario.isEmpty() || !valida) throw new Fallo(Fallo.Codigo.NO_AUTENTICADO, CREDENCIALES_INVALIDAS);
        return new Sesion(usuario.get(), tokens.emitir(usuario.get()));
    }

    public Usuario perfil(Acceso.Identidad identidad) {
        Acceso.autenticado(identidad);
        return usuarios.porId(identidad.usuarioId())
                .filter(u -> u.rol() == identidad.rol())
                .orElseThrow(() -> new Fallo(Fallo.Codigo.NO_AUTENTICADO));
    }

    private Usuario registrar(String nombre, String correo, String clave, Acceso.Rol rol) {
        Usuario.validarClave(clave);
        var usuario = new Usuario(UUID.randomUUID(), nombre, correo, claves.cifrar(clave), rol, reloj.instant());
        if (!usuarios.insertar(usuario)) throw new Fallo(Fallo.Codigo.CONFLICTO, "El correo ya está registrado");
        return usuario;
    }
}

