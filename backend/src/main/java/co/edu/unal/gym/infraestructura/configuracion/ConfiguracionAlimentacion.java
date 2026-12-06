package co.edu.unal.gym.infraestructura.configuracion;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioAlimentacion;
import co.edu.unal.gym.aplicacion.ServicioContenido;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ConfiguracionAlimentacion {
    @Bean
    ServicioAlimentacion alimentacion(ServicioAlimentacion.Repositorio repositorio, Acceso acceso) {
        return new ServicioAlimentacion(repositorio, acceso);
    }

    @Bean
    ServicioContenido contenido(ServicioContenido.Repositorio repositorio, Acceso acceso) {
        return new ServicioContenido(repositorio, acceso);
    }
}

