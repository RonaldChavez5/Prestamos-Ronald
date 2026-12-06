package co.edu.unal.gym;

import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "gym.jwt.secreto=alimentacion-http-pruebas-32-bytes-0123456789",
    "gym.coach.correo=coach-alimentacion@pruebas.test",
    "gym.coach.clave=CoachPruebas123",
    "spring.datasource.url=jdbc:h2:mem:alimentacion-http;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
class ApiAlimentacionHttpTest {
    @LocalServerPort int puerto;
    @Autowired ObjectMapper json;
    private final HttpClient http = HttpClient.newHttpClient();
    private String coach;
    private String alumno;
    private String alumnoId;

    @BeforeEach void prepararAsignacion() throws Exception {
        coach = login("coach-alimentacion@pruebas.test", "CoachPruebas123");
        String correo = "alumno-" + UUID.randomUUID() + "@pruebas.test";
        var registro = enviar("POST", "/api/auth/registro", null, json.createObjectNode().put("nombre", "Ana").put("correo", correo).put("clave", "ClaveSegura123"));
        assertEquals(201, registro.statusCode(), registro.body());
        alumno = login(correo, "ClaveSegura123");
        var asignacion = enviar("POST", "/api/alumnos/asignaciones", coach, json.createObjectNode().put("correo", correo));
        assertEquals(201, asignacion.statusCode(), asignacion.body());
        alumnoId = json.readTree(asignacion.body()).get("id").asText();
    }
    private ObjectNode datos() {
        var cuerpo = json.createObjectNode().put("nombre", "Plan semanal").put("inicio", "2026-12-01").put("fin", "2026-12-07").put("indicaciones", "Agua");
        var comida = cuerpo.putArray("comidas").addObject().put("id", UUID.randomUUID().toString()).put("nombre", "Desayuno").put("hora", "07:00");
        comida.putArray("porciones").addObject().put("alimento", "Avena").put("cantidad", 50).put("unidad", "GRAMOS");
        return cuerpo;
    }
    private JsonNode crear() throws Exception {
        var respuesta = enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, datos());
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        return json.readTree(respuesta.body());
    }
    @Test void crearDevuelve201LocationYDetallePersistido() throws Exception {
        var entrada = datos();
        var respuesta = enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, entrada);
        assertEquals(201, respuesta.statusCode(), respuesta.body());
        var creado = json.readTree(respuesta.body());
        String ruta = respuesta.headers().firstValue("Location").orElseThrow();
        assertEquals("/api/planes/" + creado.get("id").asText(), ruta);
        var detalle = enviar("GET", ruta, coach, null);
        assertEquals(200, detalle.statusCode()); assertEquals(creado, json.readTree(detalle.body()));
        assertEquals(entrada.get("comidas").get(0).get("porciones"), creado.get("comidas").get(0).get("porciones"));
    }
    @Test void fechaInvalidaDevuelve400YNoPersiste() throws Exception {
        var entrada = datos().put("fin", "2026-11-30");
        var respuesta = enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, entrada);
        assertEquals(400, respuesta.statusCode(), respuesta.body());
        var listado = enviar("GET", "/api/alumnos/" + alumnoId + "/planes", coach, null);
        assertEquals(200, listado.statusCode()); assertEquals(0, json.readTree(listado.body()).size());
    }
    @Test void planInexistenteDevuelve404() throws Exception {
        var respuesta = enviar("GET", "/api/planes/" + UUID.randomUUID(), coach, null);
        assertEquals(404, respuesta.statusCode(), respuesta.body());
    }
    @Test void alumnoConsultaSuPlanYNoPuedeModificarlo() throws Exception {
        var creado = crear(); String ruta = "/api/planes/" + creado.get("id").asText();
        var lista = enviar("GET", "/api/alumno/planes", alumno, null);
        assertEquals(200, lista.statusCode()); assertEquals(creado, json.readTree(lista.body()).get(0));
        assertEquals(200, enviar("GET", ruta, alumno, null).statusCode());
        assertEquals(403, enviar("PUT", ruta, alumno, datos().put("version", 0)).statusCode());
    }
    @Test void actualizarIncrementaVersionYRechazaEdicionObsoleta() throws Exception {
        var creado = crear(); String ruta = "/api/planes/" + creado.get("id").asText();
        var entrada = datos().put("nombre", "Actualizado").put("version", 0);
        var actualizado = enviar("PUT", ruta, coach, entrada);
        assertEquals(200, actualizado.statusCode(), actualizado.body());
        assertEquals(1, json.readTree(actualizado.body()).get("version").asLong());
        assertEquals(409, enviar("PUT", ruta, coach, entrada.put("nombre", "Obsoleto")).statusCode());
        assertEquals("Actualizado", json.readTree(enviar("GET", ruta, alumno, null).body()).get("nombre").asText());
    }
    @Test void revocarAsignacionOcultaPlanesYRechazaConsulta() throws Exception {
        var creado = crear();
        assertEquals(204, enviar("DELETE", "/api/alumnos/" + alumnoId + "/asignacion", coach, null).statusCode());
        var lista = enviar("GET", "/api/alumno/planes", alumno, null);
        assertEquals(200, lista.statusCode()); assertEquals(0, json.readTree(lista.body()).size());
        assertEquals(403, enviar("GET", "/api/planes/" + creado.get("id").asText(), alumno, null).statusCode());
    }
    @Test void consultaSinTokenDevuelve401() throws Exception {
        assertEquals(401, enviar("GET", "/api/alumno/planes", null, null).statusCode());
    }
    @Test void alumnoSinPlanesRecibeListaVacia() throws Exception {
        var respuesta = enviar("GET", "/api/alumno/planes", alumno, null);
        assertEquals(200, respuesta.statusCode()); assertEquals(0, json.readTree(respuesta.body()).size());
    }
    @Test void alumnoAjenoNoPuedeConsultarPlan() throws Exception {
        var creado = crear();
        String correo = "ajeno-" + UUID.randomUUID() + "@pruebas.test";
        assertEquals(201, enviar("POST", "/api/auth/registro", null, json.createObjectNode().put("nombre", "Luis").put("correo", correo).put("clave", "ClaveSegura123")).statusCode());
        var ajeno = login(correo, "ClaveSegura123");
        assertEquals(403, enviar("GET", "/api/planes/" + creado.get("id").asText(), ajeno, null).statusCode());
        assertEquals(0, json.readTree(enviar("GET", "/api/alumno/planes", ajeno, null).body()).size());
    }
    @Test void coachSinAsignacionNoPuedeCrearPlan() throws Exception {
        assertEquals(204, enviar("DELETE", "/api/alumnos/" + alumnoId + "/asignacion", coach, null).statusCode());
        assertEquals(403, enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, datos()).statusCode());
        assertEquals(0, json.readTree(enviar("GET", "/api/alumno/planes", alumno, null).body()).size());
    }
    @Test void cantidadCeroYListaDeComidasVaciaDevuelvenCamposInvalidos() throws Exception {
        var entrada = datos();
        ((ObjectNode) entrada.get("comidas").get(0).get("porciones").get(0)).put("cantidad", 0);
        var respuesta = enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, entrada);
        assertEquals(400, respuesta.statusCode());
        assertTrue(json.readTree(respuesta.body()).get("campos").toString().contains("cantidad"));
        entrada.putArray("comidas");
        respuesta = enviar("POST", "/api/alumnos/" + alumnoId + "/planes", coach, entrada);
        assertEquals(400, respuesta.statusCode());
        assertTrue(json.readTree(respuesta.body()).get("campos").toString().contains("comidas"));
    }
    private String login(String correo, String clave) throws Exception {
        var respuesta = enviar("POST", "/api/auth/login", null, json.createObjectNode().put("correo", correo).put("clave", clave));
        assertEquals(200, respuesta.statusCode(), respuesta.body());
        return json.readTree(respuesta.body()).get("accessToken").asText();
    }
    private HttpResponse<String> enviar(String metodo, String ruta, String token, JsonNode cuerpo) throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta)).header("Accept", "application/json");
        if (token != null) solicitud.header("Authorization", "Bearer " + token);
        if (cuerpo != null) solicitud.header("Content-Type", "application/json");
        solicitud.method(metodo, cuerpo == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)));
        return http.send(solicitud.build(), HttpResponse.BodyHandlers.ofString());
    }
}

