package co.edu.unal.gym.infraestructura.configuracion;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import org.springframework.boot.env.PropertySourceLoader;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.Resource;

/**
 * Lee backend/.env como UTF-8.
 *
 * Spring Boot carga los archivos .properties como ISO-8859-1, así que un .env escrito en UTF-8 e
 * importado como ".env[.properties]" convertía "Ana Pérez" en "Ana PÃ©rez". Este cargador atiende la
 * extensión "env" (spring.config.import=optional:file:.env[.env]) y decodifica en UTF-8. Al cargarse en
 * la misma fase que application.properties, variables como SPRING_PROFILES_ACTIVE siguen funcionando.
 * Se registra en META-INF/spring.factories.
 */
public class CargadorEnvUtf8 implements PropertySourceLoader {

    @Override
    public String[] getFileExtensions() {
        return new String[] {"env"};
    }

    @Override
    public List<PropertySource<?>> load(String nombre, Resource recurso) throws IOException {
        var propiedades = new Properties();
        try (Reader lector = new InputStreamReader(recurso.getInputStream(), StandardCharsets.UTF_8)) {
            propiedades.load(lector);
        }
        if (propiedades.isEmpty()) return List.of();
        Map<String, Object> valores = new LinkedHashMap<>();
        propiedades.stringPropertyNames().stream().sorted()
                .forEach(clave -> valores.put(clave, propiedades.getProperty(clave)));
        return List.of(new MapPropertySource(nombre, valores));
    }
}

