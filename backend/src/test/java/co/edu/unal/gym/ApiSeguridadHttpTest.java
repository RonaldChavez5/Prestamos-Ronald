package co.edu.unal.gym;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/**
 * Integración de la API con peticiones HTTP reales: levanta la aplicación completa en un puerto aleatorio,
 * con la cadena de seguridad real y H2 en memoria. Cubre el acceso (HU02) y las respuestas 200, 401 y 403,
 * incluido un token vencido firmado con el secreto correcto.
 * No necesita datos manuales: cada prueba registra su propio alumno y el coach lo crea SemillaCoach.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "gym.jwt.secreto=" + ApiSeguridadHttpTest.SECRETO,
        "gym.coach.correo=coach-http@pruebas.test",
        "gym.coach.clave=CoachPruebas123",
        "gym.cors.origenes=http://localhost:5173",
        "spring.datasource.url=jdbc:h2:mem:pruebas-http;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class ApiSeguridadHttpTest {
    static final String SECRETO = "clave-de-pruebas-http-con-mas-de-32-bytes-0123456789";
    private static final String CLAVE_ALUMNO = "claveSegura1";

    @LocalServerPort int puerto;
    @Autowired ObjectMapper json;

    private final HttpClient http = HttpClient.newHttpClient();
    private String correoAlumno;

    @BeforeEach
    void registrarAlumno() throws Exception {
        correoAlumno = "alumno-" + UUID.randomUUID() + "@pruebas.test";
        var respuesta = enviar("POST", "/api/auth/registro", null,
                "{\"nombre\":\"Ana\",\"correo\":\"" + correoAlumno + "\",\"clave\":\"" + CLAVE_ALUMNO + "\"}");
        assertEquals(201, respuesta.statusCode(), respuesta.body());
    }

    @Test
    void login_conCredencialesValidas_responde200ConTokenBearerDeVidaCorta() throws Exception {
        // Actuar
        var respuesta = enviar("POST", "/api/auth/login", null,
                "{\"correo\":\"" + correoAlumno + "\",\"clave\":\"" + CLAVE_ALUMNO + "\"}");

        // Comprobar
        assertEquals(200, respuesta.statusCode());
        var cuerpo = json.readTree(respuesta.body());
        assertEquals("Bearer", cuerpo.get("tipo").asText());
        assertEquals(3, cuerpo.get("accessToken").asText().split("\\.").length, "Un JWT tiene tres partes");
        assertTrue(cuerpo.get("expiraEn").asLong() > 0 && cuerpo.get("expiraEn").asLong() <= 900);
        assertEquals("ALUMNO", cuerpo.get("usuario").get("rol").asText());
    }

    @Test
    void perfil_conTokenValido_responde200ConLosDatosDelUsuario() throws Exception {
        // Preparar
        var token = login(correoAlumno, CLAVE_ALUMNO);

        // Actuar
        var respuesta = enviar("GET", "/api/auth/yo", token, null);

        // Comprobar
        assertEquals(200, respuesta.statusCode());
        assertEquals(correoAlumno, json.readTree(respuesta.body()).get("correo").asText());
    }

    @Test
    void misRutinas_sinToken_responde401ConCabeceraWwwAuthenticate() throws Exception {
        // Actuar
        var respuesta = enviar("GET", "/api/alumno/rutinas", null, null);

        // Comprobar
        assertEquals(401, respuesta.statusCode());
        assertTrue(respuesta.headers().firstValue("WWW-Authenticate").orElse("").startsWith("Bearer"));
        assertEquals("401", json.readTree(respuesta.body()).get("codigo").asText());
    }

    @Test
    void misRutinas_conTokenAlterado_responde401() throws Exception {
        // Preparar: se cambia el primer carácter de la firma (el último puede llevar bits de relleno)
        var token = login(correoAlumno, CLAVE_ALUMNO);
        int inicioFirma = token.lastIndexOf('.') + 1;
        char original = token.charAt(inicioFirma);
        var alterado = token.substring(0, inicioFirma) + (original == 'A' ? 'B' : 'A') + token.substring(inicioFirma + 1);

        // Actuar
        var respuesta = enviar("GET", "/api/alumno/rutinas", alterado, null);

        // Comprobar
        assertEquals(401, respuesta.statusCode());
    }

    @Test
    void misRutinas_conTokenVencidoFirmadoConElSecretoCorrecto_responde401() throws Exception {
        // Preparar: dos tokens idénticos y bien firmados; solo cambia el vencimiento
        long ahora = Instant.now().getEpochSecond();
        var vigente = jwtFirmado(ahora + 600);
        var vencido = jwtFirmado(ahora - 3600);

        // Actuar
        var control = enviar("GET", "/api/alumno/rutinas", vigente, null);
        var respuesta = enviar("GET", "/api/alumno/rutinas", vencido, null);

        // Comprobar: el control demuestra que el token está bien construido, así que el 401 es por vencimiento
        assertEquals(200, control.statusCode(), control.body());
        assertEquals(401, respuesta.statusCode());
        assertTrue(respuesta.headers().firstValue("WWW-Authenticate").orElse("").startsWith("Bearer"));
    }

    @Test
    void misRutinas_conTokenDeCoach_responde403PorRolInsuficiente() throws Exception {
        // Preparar
        var tokenCoach = login("coach-http@pruebas.test", "CoachPruebas123");

        // Actuar
        var respuesta = enviar("GET", "/api/alumno/rutinas", tokenCoach, null);

        // Comprobar
        assertEquals(403, respuesta.statusCode());
        assertEquals("403", json.readTree(respuesta.body()).get("codigo").asText());
    }

    @Test
    void login_conClaveIncorrecta_responde401ConMensajeGenericoYSinToken() throws Exception {
        // Actuar
        var respuesta = enviar("POST", "/api/auth/login", null,
                "{\"correo\":\"" + correoAlumno + "\",\"clave\":\"otraClave99\"}");

        // Comprobar
        assertEquals(401, respuesta.statusCode());
        JsonNode cuerpo = json.readTree(respuesta.body());
        assertEquals("Credenciales inválidas", cuerpo.get("mensaje").asText());
        assertFalse(cuerpo.has("accessToken"));
    }

    /** JWT HS256 con los mismos claims que emite EmisorTokensJwt, firmado con el secreto de esta prueba. */
    private static String jwtFirmado(long expira) throws Exception {
        var b64 = Base64.getUrlEncoder().withoutPadding();
        var cabecera = b64.encodeToString("{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8));
        var datos = b64.encodeToString(("{\"iss\":\"gym-api\",\"sub\":\"" + UUID.randomUUID() + "\",\"iat\":"
                + (expira - 900) + ",\"exp\":" + expira + ",\"rol\":\"ALUMNO\"}").getBytes(StandardCharsets.UTF_8));
        var mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRETO.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        var firma = b64.encodeToString(mac.doFinal((cabecera + "." + datos).getBytes(StandardCharsets.UTF_8)));
        return cabecera + "." + datos + "." + firma;
    }

    private String login(String correo, String clave) throws Exception {
        var respuesta = enviar("POST", "/api/auth/login", null,
                "{\"correo\":\"" + correo + "\",\"clave\":\"" + clave + "\"}");
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        return json.readTree(respuesta.body()).get("accessToken").asText();
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, String cuerpo)
            throws IOException, InterruptedException {
        var peticion = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .header("Accept", "application/json");
        if (token != null) peticion.header("Authorization", "Bearer " + token);
        if (cuerpo != null) {
            peticion.header("Content-Type", "application/json")
                    .method(metodo, HttpRequest.BodyPublishers.ofString(cuerpo));
        } else {
            peticion.method(metodo, HttpRequest.BodyPublishers.noBody());
        }
        return http.send(peticion.build(), HttpResponse.BodyHandlers.ofString());
    }
}

