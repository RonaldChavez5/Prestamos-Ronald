package co.edu.unal.gym.dominio;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.edu.unal.gym.aplicacion.Acceso;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Reglas de identidad: correo normalizado, clave válida y hash que nunca se expone (HU01 y HU02). */
class UsuarioTest {

    private static Usuario usuario(String correo, String hash) {
        return new Usuario(UUID.randomUUID(), "Ana Pérez", correo, hash, Acceso.Rol.ALUMNO, Instant.EPOCH);
    }

    @Test
    void crear_normalizaElCorreoAMinusculasSinEspacios() {
        var usuario = usuario("  Ana@Correo.TEST ", "$2a$12$hash");
        assertEquals("ana@correo.test", usuario.correo());
    }

    @ParameterizedTest
    @ValueSource(strings = {"sin-arroba", "dos@@correo.test", "ana@correo", "ana @correo.test"})
    void normalizarCorreo_conFormatoInvalido_seRechaza(String correo) {
        assertThrows(IllegalArgumentException.class, () -> Usuario.normalizarCorreo(correo));
    }

    @Test
    void crear_conHashVacio_seRechaza() {
        assertThrows(IllegalArgumentException.class, () -> usuario("ana@correo.test", "   "));
    }

    @Test
    void toString_noExponeElHashDeLaClave() {
        // Preparar
        var usuario = usuario("ana@correo.test", "$2a$12$secretoSecreto");

        // Actuar
        var texto = usuario.toString();

        // Comprobar
        assertFalse(texto.contains("secretoSecreto"));
        assertTrue(texto.contains("ana@correo.test"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc1", "solamenteLetras", "12345678"})
    void validarClave_cortaOSinLetrasYNumeros_seRechaza(String clave) {
        assertThrows(IllegalArgumentException.class, () -> Usuario.validarClave(clave));
    }

    @Test
    void validarClave_conOchoCaracteresConLetrasYNumeros_seAcepta() {
        assertDoesNotThrow(() -> Usuario.validarClave("clave123"));
    }

    @Test
    void validarClave_conExactamente72Bytes_seAcepta() {
        assertDoesNotThrow(() -> Usuario.validarClave("a1".repeat(36)));
    }

    @Test
    void validarClave_conMasDe72BytesPorCaracteresMultibyte_seRechaza() {
        // Preparar: 36 caracteres "ñ" ocupan 72 bytes; con un dígito más se pasa del límite de BCrypt
        var clave = "ñ".repeat(36) + "1";

        // Actuar y comprobar
        assertThrows(IllegalArgumentException.class, () -> Usuario.validarClave(clave));
    }
}

