package co.edu.unal.gym;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

/** Pruebas HTTP de extremo a extremo con la seguridad real, H2 en memoria y el coach sembrado. */
@SpringBootTest(properties = {
        "gym.jwt.secreto=clave-de-pruebas-que-tiene-mas-de-32-bytes-0123456789",
        "gym.coach.correo=coach@pruebas.test",
        "gym.coach.clave=CoachPruebas123",
        "gym.cors.origenes=http://localhost:5173",
        "spring.datasource.url=jdbc:h2:mem:pruebas-api;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class ApiAccesoRutinasTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired JdbcClient jdbc;

    @Test
    void flujoCompletoDeAccesoYRutinas() throws Exception {
        var correo = "alumno-" + UUID.randomUUID() + "@pruebas.test";

        // Registro público: crea ALUMNO y nunca devuelve la clave ni su hash
        var registro = cuerpo(mvc.perform(json(post("/api/auth/registro"),
                        "{\"nombre\":\"Ana\",\"correo\":\"" + correo + "\",\"clave\":\"claveSegura1\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.rol").value("ALUMNO"))
                .andExpect(jsonPath("$.clave").doesNotExist())
                .andExpect(jsonPath("$.hashClave").doesNotExist()));
        var alumnoId = registro.get("id").asText();

        var hash = jdbc.sql("SELECT hash_clave FROM usuarios WHERE id = :id").param("id", UUID.fromString(alumnoId))
                .query(String.class).single();
        org.junit.jupiter.api.Assertions.assertTrue(hash.startsWith("$2"), "La clave debe guardarse con BCrypt");

        // Registro con rol inyectado: el campo no está permitido
        mvc.perform(json(post("/api/auth/registro"),
                        "{\"nombre\":\"X\",\"correo\":\"x@pruebas.test\",\"clave\":\"claveSegura1\",\"rol\":\"COACH\"}"))
                .andExpect(status().isBadRequest());
        // Datos inválidos
        mvc.perform(json(post("/api/auth/registro"), "{\"nombre\":\"\",\"correo\":\"no-es-correo\",\"clave\":\"corta\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("400"))
                .andExpect(jsonPath("$.campos", hasSize(3)));
        // Correo repetido
        mvc.perform(json(post("/api/auth/registro"),
                        "{\"nombre\":\"Ana\",\"correo\":\"" + correo + "\",\"clave\":\"claveSegura1\"}"))
                .andExpect(status().isConflict());

        // Login
        mvc.perform(json(post("/api/auth/login"), "{\"correo\":\"" + correo + "\",\"clave\":\"incorrecta1\"}"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.mensaje").value("Credenciales inválidas"));
        var tokenAlumno = login(correo, "claveSegura1");
        var tokenCoach = login("coach@pruebas.test", "CoachPruebas123");

        // 401: sin token, token inválido
        mvc.perform(get("/api/auth/yo")).andExpect(status().isUnauthorized())
                .andExpect(header().string(HttpHeaders.WWW_AUTHENTICATE, startsWith("Bearer")))
                .andExpect(jsonPath("$.codigo").value("401"));
        mvc.perform(get("/api/auth/yo").header(HttpHeaders.AUTHORIZATION, "Bearer no.es.valido"))
                .andExpect(status().isUnauthorized());
        mvc.perform(conToken(get("/api/auth/yo"), tokenAlumno)).andExpect(status().isOk())
                .andExpect(jsonPath("$.correo").value(correo));

        // Alumnos: 403 para alumno, asignación del coach
        mvc.perform(conToken(get("/api/alumnos"), tokenAlumno)).andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("403"));
        mvc.perform(conToken(json(post("/api/alumnos/asignaciones"), "{\"correo\":\"" + correo + "\"}"), tokenCoach))
                .andExpect(status().isCreated());
        mvc.perform(conToken(json(post("/api/alumnos/asignaciones"), "{\"correo\":\"" + correo + "\"}"), tokenCoach))
                .andExpect(status().isOk());
        mvc.perform(conToken(get("/api/alumnos"), tokenCoach)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(alumnoId)));
        mvc.perform(conToken(get("/api/alumnos/" + UUID.randomUUID()), tokenCoach)).andExpect(status().isForbidden());
        mvc.perform(conToken(get("/api/alumnos?limite=51"), tokenCoach)).andExpect(status().isBadRequest());

        // Ejercicios
        var sentadilla = cuerpo(mvc.perform(conToken(json(post("/api/ejercicios"),
                "{\"nombre\":\"Sentadilla\",\"grupo\":\"PIERNAS\"}"), tokenCoach)).andExpect(status().isCreated())).get("id").asText();
        var remo = cuerpo(mvc.perform(conToken(json(post("/api/ejercicios"),
                "{\"nombre\":\"Remo\",\"grupo\":\"ESPALDA\"}"), tokenCoach)).andExpect(status().isCreated())).get("id").asText();
        mvc.perform(conToken(json(post("/api/ejercicios"), "{\"nombre\":\"X\",\"grupo\":\"CORE\"}"), tokenAlumno))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(json(post("/api/ejercicios"), "{\"nombre\":\"X\",\"grupo\":\"NO_EXISTE\"}"), tokenCoach))
                .andExpect(status().isBadRequest());

        // Rutinas: crear
        var rutina = """
                {"nombre":"Fuerza","objetivo":"Base","dias":["LUNES","JUEVES"],
                 "ejercicios":[{"ejercicioId":"%s","series":4,"repeticiones":10,"descansoSegundos":90,"notas":"Controlar"},
                               {"ejercicioId":"%s","series":3,"repeticiones":12,"descansoSegundos":60}]}""".formatted(sentadilla, remo);
        mvc.perform(json(post("/api/alumnos/" + alumnoId + "/rutinas"), rutina)).andExpect(status().isUnauthorized());
        mvc.perform(conToken(json(post("/api/alumnos/" + alumnoId + "/rutinas"), rutina), tokenAlumno))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(json(post("/api/alumnos/" + alumnoId + "/rutinas"),
                        "{\"nombre\":\"\",\"dias\":[],\"ejercicios\":[{\"ejercicioId\":\"" + sentadilla + "\",\"series\":0,\"repeticiones\":10,\"descansoSegundos\":60}]}"),
                        tokenCoach))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.campos[*].campo", hasItem("ejercicios[0].series")));
        var creada = cuerpo(mvc.perform(conToken(json(post("/api/alumnos/" + alumnoId + "/rutinas"), rutina), tokenCoach))
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.version").value(0))
                .andExpect(jsonPath("$.ejercicios", hasSize(2))));
        var rutinaId = creada.get("id").asText();

        // Consultas
        mvc.perform(conToken(get("/api/alumno/rutinas"), tokenAlumno)).andExpect(status().isOk())
                .andExpect(jsonPath("$[*].id", hasItem(rutinaId)));
        mvc.perform(conToken(get("/api/alumno/rutinas"), tokenCoach)).andExpect(status().isForbidden());
        mvc.perform(conToken(get("/api/alumnos/" + alumnoId + "/rutinas"), tokenCoach)).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(conToken(get("/api/rutinas/" + rutinaId), tokenAlumno)).andExpect(status().isOk())
                .andExpect(jsonPath("$.ejercicios[0].orden").value(1));
        mvc.perform(conToken(get("/api/ejercicios/" + sentadilla), tokenAlumno)).andExpect(status().isOk());
        mvc.perform(conToken(get("/api/rutinas/no-es-uuid"), tokenCoach)).andExpect(status().isBadRequest());

        // Actualizar con versión y conflicto
        var edicion = """
                {"nombre":"Fuerza v2","objetivo":"Base","dias":["MARTES"],
                 "ejercicios":[{"ejercicioId":"%s","series":5,"repeticiones":5,"descansoSegundos":120}],"version":%d}""";
        mvc.perform(conToken(json(put("/api/rutinas/" + rutinaId), edicion.formatted(remo, 0)), tokenAlumno))
                .andExpect(status().isForbidden());
        mvc.perform(conToken(json(put("/api/rutinas/" + rutinaId), edicion.formatted(remo, 0)), tokenCoach))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.version").value(1))
                .andExpect(jsonPath("$.ejercicios", hasSize(1)));
        mvc.perform(conToken(json(put("/api/rutinas/" + rutinaId), edicion.formatted(remo, 0)), tokenCoach))
                .andExpect(status().isConflict());

        // Eliminar con versión
        mvc.perform(conToken(delete("/api/rutinas/" + rutinaId + "?version=0"), tokenCoach)).andExpect(status().isConflict());
        mvc.perform(conToken(delete("/api/rutinas/" + rutinaId + "?version=1"), tokenAlumno)).andExpect(status().isForbidden());
        mvc.perform(conToken(delete("/api/rutinas/" + rutinaId + "?version=1"), tokenCoach)).andExpect(status().isNoContent());
        mvc.perform(conToken(get("/api/rutinas/" + rutinaId), tokenCoach)).andExpect(status().isNotFound());

        // Revocar la relación corta el acceso del coach a los datos del alumno
        mvc.perform(conToken(delete("/api/alumnos/" + alumnoId + "/asignacion"), tokenCoach)).andExpect(status().isNoContent());
        mvc.perform(conToken(get("/api/alumnos/" + alumnoId + "/rutinas"), tokenCoach)).andExpect(status().isForbidden());
    }

    @Test
    void erroresNoExponenTrazasYCorsLimitado() throws Exception {
        var respuesta = mvc.perform(json(post("/api/auth/login"), "{ esto no es json"))
                .andExpect(status().isBadRequest())
                .andReturn().getResponse().getContentAsString();
        assertFalse(respuesta.contains("Exception"), "El error no debe exponer clases internas");
        assertFalse(respuesta.contains("at co.edu"), "El error no debe exponer trazas");

        mvc.perform(options("/api/auth/login").header(HttpHeaders.ORIGIN, "http://localhost:5173")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173"));
        mvc.perform(options("/api/auth/login").header(HttpHeaders.ORIGIN, "https://sitio-malicioso.example")
                        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN));
        mvc.perform(get("/api/no-existe")).andExpect(status().isUnauthorized());
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/actuator/env")).andExpect(status().isUnauthorized());
        mvc.perform(get("/docs/openapi-acceso-rutinas.yaml")).andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.content()
                        .string(not(org.hamcrest.Matchers.emptyString())));
    }

    private String login(String correo, String clave) throws Exception {
        var sesion = cuerpo(mvc.perform(json(post("/api/auth/login"), "{\"correo\":\"" + correo + "\",\"clave\":\"" + clave + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(org.hamcrest.Matchers.lessThanOrEqualTo(900))));
        return sesion.get("accessToken").asText();
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder peticion, String cuerpo) {
        return peticion.contentType(MediaType.APPLICATION_JSON).content(cuerpo);
    }

    private static MockHttpServletRequestBuilder conToken(MockHttpServletRequestBuilder peticion, String token) {
        return peticion.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
    }

    private JsonNode cuerpo(org.springframework.test.web.servlet.ResultActions resultado) throws Exception {
        return json.readTree(resultado.andReturn().getResponse().getContentAsString());
    }
}

