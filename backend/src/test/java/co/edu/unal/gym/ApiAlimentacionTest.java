package co.edu.unal.gym;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.api.Assertions.*;

import co.edu.unal.gym.aplicacion.ServicioAlimentacion;
import co.edu.unal.gym.aplicacion.ServicioContenido;
import co.edu.unal.gym.dominio.ContenidoEjercicio;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.*;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@SpringBootTest(properties = {
        "gym.jwt.secreto=clave-prueba-alimentacion-larga-01234567890123456789",
        "gym.coach.correo=coach@alimentacion.test",
        "gym.coach.clave=CoachPruebas123",
        "spring.datasource.url=jdbc:h2:mem:alimentacion;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
@AutoConfigureMockMvc
class ApiAlimentacionTest {
    @Autowired MockMvc mvc;
    @Autowired ObjectMapper json;
    @Autowired ServicioAlimentacion.Repositorio planes;
    @Autowired ServicioContenido.Repositorio contenidos;

    private ResultActions enviar(MockHttpServletRequestBuilder req, String token, Object body) throws Exception {
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (body != null) req.contentType("application/json").content(json.writeValueAsString(body));
        return mvc.perform(req);
    }

    private JsonNode cuerpo(ResultActions r) throws Exception {
        return json.readTree(r.andReturn().getResponse().getContentAsString());
    }

    private String login(String correo, String clave) throws Exception {
        return cuerpo(enviar(post("/api/auth/login"), null, Map.of("correo", correo, "clave", clave))
                .andExpect(status().isOk())).get("accessToken").asText();
    }

    @Test
    void alimentacionYContenidoConJwtYPersistencia() throws Exception {
        String correo = "alumno" + UUID.randomUUID() + "@test.example";
        String id = cuerpo(enviar(post("/api/auth/registro"), null,
                Map.of("nombre", "Ana", "correo", correo, "clave", "ClaveSegura123"))
                .andExpect(status().isCreated())).get("id").asText();
        String coach = login("coach@alimentacion.test", "CoachPruebas123");
        String alumno = login(correo, "ClaveSegura123");
        enviar(post("/api/alumnos/asignaciones"), coach, Map.of("correo", correo)).andExpect(status().isCreated());
        var plan = new LinkedHashMap<String, Object>(Map.of(
                "nombre", "Plan semanal", "inicio", "2026-11-24", "fin", "2026-11-30", "indicaciones", "",
                "comidas", List.of(Map.of("id", UUID.randomUUID(), "nombre", "Desayuno", "hora", "07:00",
                        "porciones", List.of(Map.of("alimento", "Avena", "cantidad", 40, "unidad", "GRAMOS"))))));
        String ruta = "/api/alumnos/" + id + "/planes";
        enviar(post(ruta), null, plan).andExpect(status().isUnauthorized());
        enviar(post(ruta), alumno, plan).andExpect(status().isForbidden());
        String planId = cuerpo(enviar(post(ruta), coach, plan).andExpect(status().isCreated())
                .andExpect(header().exists("Location"))).get("id").asText();
        enviar(get("/api/planes/" + planId), alumno, null).andExpect(status().isOk())
                .andExpect(jsonPath("$.comidas[0].porciones[0].cantidad").value(40));
        enviar(get("/api/alumno/planes"), coach, null).andExpect(status().isForbidden());
        enviar(get("/api/alumno/planes"), alumno, null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(1)));
        enviar(get(ruta + "?limite=51"), coach, null).andExpect(status().isBadRequest());
        enviar(get(ruta + "?offset=1&limite=1"), coach, null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        var invalido = new LinkedHashMap<>(plan);
        invalido.put("comidas", List.of());
        enviar(post(ruta), coach, invalido).andExpect(status().isBadRequest());
        invalido.put("comidas", Arrays.asList((Object) null));
        enviar(post(ruta), coach, invalido).andExpect(status().isBadRequest());
        invalido.put("comidas", plan.get("comidas"));
        invalido.remove("inicio");
        enviar(post(ruta), coach, invalido).andExpect(status().isBadRequest());
        plan.put("version", 0);
        enviar(put("/api/planes/" + planId), coach, plan).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        enviar(put("/api/planes/" + planId), coach, plan).andExpect(status().isConflict());
        enviar(delete("/api/planes/" + planId + "?version=0"), coach, null).andExpect(status().isConflict());
        var actual = planes.buscar(UUID.fromString(planId)).orElseThrow();
        assertFalse(planes.insertar(actual));
        assertFalse(planes.reemplazar(actual, 0));
        assertFalse(planes.eliminar(actual.id(), 0));
        assertEquals(1, planes.buscar(actual.id()).orElseThrow().version());

        String ejercicio = cuerpo(enviar(post("/api/ejercicios"), coach,
                Map.of("nombre", "Sentadilla", "grupo", "PIERNAS"))
                .andExpect(status().isCreated())).get("id").asText();
        String contenido = "/api/ejercicios/" + ejercicio + "/contenido";
        var datos = new LinkedHashMap<String, Object>(Map.of("nombre", "Sentadilla",
                "instrucciones", "Flexionar rodillas", "recurso", Map.of("tipo", "VIDEO",
                "url", "https://example.com/video", "descripcion", "Ejemplo"), "version", -1));
        enviar(put(contenido), alumno, datos).andExpect(status().isForbidden());
        enviar(put(contenido), coach, datos).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(0));
        enviar(get(contenido), alumno, null).andExpect(status().isForbidden());
        enviar(post("/api/alumnos/" + id + "/rutinas"), coach, Map.of("nombre", "Rutina", "objetivo", "Fuerza",
                "dias", List.of("LUNES"), "ejercicios", List.of(Map.of("ejercicioId", ejercicio,
                "series", 3, "repeticiones", 10, "descansoSegundos", 60)))).andExpect(status().isCreated());
        enviar(get(contenido), alumno, null).andExpect(status().isOk()).andExpect(jsonPath("$.recurso.tipo").value("VIDEO"));
        enviar(put(contenido), coach, datos).andExpect(status().isConflict());
        datos.put("version", 0);
        datos.put("recurso", Map.of("tipo", "VIDEO", "url", "javascript:alert(1)", "descripcion", "Ejemplo"));
        enviar(put(contenido), coach, datos).andExpect(status().isBadRequest());
        datos.put("recurso", Map.of("tipo", "IMAGEN", "url", "https://example.com/foto.jpg", "descripcion", "Ejemplo"));
        enviar(put(contenido), coach, datos).andExpect(status().isOk()).andExpect(jsonPath("$.version").value(1));
        var guardado = contenidos.buscar(UUID.fromString(ejercicio)).orElseThrow();
        assertEquals(ContenidoEjercicio.Tipo.IMAGEN, guardado.recurso().tipo());
        assertFalse(contenidos.guardar(guardado, -1));
        assertFalse(contenidos.guardar(guardado, 0));

        String ajenoCorreo = "ajeno" + UUID.randomUUID() + "@test.example";
        enviar(post("/api/auth/registro"), null, Map.of("nombre", "Otro", "correo", ajenoCorreo, "clave", "ClaveSegura123"))
                .andExpect(status().isCreated());
        String ajeno = login(ajenoCorreo, "ClaveSegura123");
        enviar(get("/api/planes/" + planId), ajeno, null).andExpect(status().isForbidden());
        enviar(get(contenido), ajeno, null).andExpect(status().isForbidden());
        enviar(delete("/api/alumnos/" + id + "/asignacion"), coach, null).andExpect(status().isNoContent());
        enviar(get(contenido), alumno, null).andExpect(status().isForbidden());
        enviar(get("/api/planes/" + planId), alumno, null).andExpect(status().isForbidden());
        enviar(get("/api/alumno/planes"), alumno, null).andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(0)));
        enviar(post("/api/alumnos/asignaciones"), coach, Map.of("correo", correo)).andExpect(status().isCreated());
        enviar(delete("/api/planes/" + planId + "?version=1"), coach, null).andExpect(status().isNoContent());
        enviar(get("/api/planes/" + planId), coach, null).andExpect(status().isNotFound());
    }
}

