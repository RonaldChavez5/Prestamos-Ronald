package co.edu.unal.gym.infraestructura.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class SaludControlador {
    @GetMapping("/api/v1/salud")
    public Map<String, String> salud() {
        return Map.of("estado", "UP");
    }
}
