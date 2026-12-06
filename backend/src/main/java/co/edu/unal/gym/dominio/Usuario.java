package co.edu.unal.gym.dominio;

import co.edu.unal.gym.aplicacion.Acceso;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Cuenta del contexto de identidad y acceso. Nunca guarda la clave en texto plano:
 * solo el hash producido por el puerto de cifrado.
 */
public record Usuario(UUID id, String nombre, String correo, String hashClave, Acceso.Rol rol, Instant creado) {
    private static final Pattern CORREO = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    /** BCrypt ignora lo que supere 72 bytes; se rechaza para no truncar claves en silencio. */
    public static final int MAXIMO_BYTES_CLAVE = 72;
    public static final int MINIMO_CLAVE = 8;

    public Usuario {
        Objects.requireNonNull(id);
        nombre = Validacion.texto(nombre, 80, "nombre");
        correo = normalizarCorreo(correo);
        Objects.requireNonNull(hashClave);
        if (hashClave.isBlank()) throw new IllegalArgumentException("hashClave: obligatorio");
        Objects.requireNonNull(rol);
        Objects.requireNonNull(creado);
    }

    public static String normalizarCorreo(String correo) {
        correo = Objects.requireNonNull(correo, "correo").strip().toLowerCase(Locale.ROOT);
        if (correo.length() > 254 || !CORREO.matcher(correo).matches()) {
            throw new IllegalArgumentException("correo: formato inválido");
        }
        return correo;
    }

    public static void validarClave(String clave) {
        Objects.requireNonNull(clave, "clave");
        int bytes = clave.getBytes(StandardCharsets.UTF_8).length;
        if (clave.length() < MINIMO_CLAVE || bytes > MAXIMO_BYTES_CLAVE) {
            throw new IllegalArgumentException("clave: entre " + MINIMO_CLAVE + " caracteres y "
                    + MAXIMO_BYTES_CLAVE + " bytes");
        }
        boolean letra = clave.chars().anyMatch(Character::isLetter);
        boolean digito = clave.chars().anyMatch(Character::isDigit);
        if (!letra || !digito) throw new IllegalArgumentException("clave: debe incluir letras y números");
    }

    /** Evita que el hash termine en logs por un toString accidental. */
    @Override
    public String toString() {
        return "Usuario[id=" + id + ", correo=" + correo + ", rol=" + rol + "]";
    }
}

