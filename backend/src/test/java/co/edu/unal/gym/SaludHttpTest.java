package co.edu.unal.gym;

import static org.junit.jupiter.api.Assertions.assertEquals;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
    "gym.jwt.secreto=secreto-exclusivo-de-pruebas-con-mas-de-32-bytes",
    "spring.datasource.url=jdbc:h2:mem:salud;MODE=PostgreSQL;DB_CLOSE_DELAY=-1"
})
class SaludHttpTest {
    @LocalServerPort int puerto;

    @Test
    void saludSinAutenticacionResponde200() throws Exception {
        var solicitud = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + "/api/v1/salud")).GET().build();
        var respuesta = HttpClient.newHttpClient().send(solicitud, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, respuesta.statusCode());
        assertEquals("{\"estado\":\"UP\"}", respuesta.body());
    }
}
