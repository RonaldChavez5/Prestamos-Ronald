package co.edu.unal.gym.infraestructura.configuracion;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.aplicacion.ServicioAlumnos;
import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import co.edu.unal.gym.aplicacion.ServicioEjercicios;
import co.edu.unal.gym.aplicacion.ServicioRutinas;
import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Composición: los servicios de aplicación no conocen Spring; aquí se les inyectan los adaptadores.
 * El módulo de alimentación y contenido registra sus servicios igual, reutilizando el bean Acceso.
 */
@Configuration
public class ConfiguracionAplicacion {

    @Bean
    Clock reloj() {
        return Clock.systemUTC();
    }

    @Bean
    ServicioAutenticacion servicioAutenticacion(ServicioAutenticacion.Usuarios usuarios,
            ServicioAutenticacion.Claves claves, ServicioAutenticacion.Tokens tokens, Clock reloj) {
        return new ServicioAutenticacion(usuarios, claves, tokens, reloj);
    }

    @Bean
    ServicioAlumnos servicioAlumnos(ServicioAlumnos.Repositorio repositorio, Clock reloj) {
        return new ServicioAlumnos(repositorio, reloj);
    }

    @Bean
    ServicioEjercicios servicioEjercicios(ServicioEjercicios.Repositorio repositorio, Acceso acceso) {
        return new ServicioEjercicios(repositorio, acceso);
    }

    @Bean
    ServicioRutinas servicioRutinas(ServicioRutinas.Repositorio repositorio, Acceso acceso) {
        return new ServicioRutinas(repositorio, acceso);
    }
}

