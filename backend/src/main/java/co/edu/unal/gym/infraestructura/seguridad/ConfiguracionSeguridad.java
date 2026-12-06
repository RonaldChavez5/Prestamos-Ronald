package co.edu.unal.gym.infraestructura.seguridad;

import co.edu.unal.gym.infraestructura.configuracion.PropiedadesGym;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Primera barrera de autorización: rutas exclusivas por rol. Los servicios de aplicación
 * vuelven a comprobar rol y pertenencia (defensa en profundidad).
 */
@Configuration
public class ConfiguracionSeguridad {

    @Bean
    SecurityFilterChain cadenaSeguridad(HttpSecurity http, RespuestasSeguridad respuestas) throws Exception {
        http
                // API sin estado con token Bearer en cabecera: no hay cookies de sesión que proteger con CSRF.
                .csrf(AbstractHttpConfigurer::disable)
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .httpBasic(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(a -> a
                        .requestMatchers(HttpMethod.POST, "/api/auth/registro", "/api/auth/login").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**", "/docs/**").permitAll()
                        .requestMatchers("/api/v1/salud", "/error", "/actuator/health", "/actuator/health/**").permitAll()
                        // Exclusivo del alumno
                        .requestMatchers("/api/alumno/**").hasRole("ALUMNO")
                        // Exclusivo del coach: gestión de alumnos y todo lo que cuelga de ellos
                        .requestMatchers("/api/alumnos", "/api/alumnos/**").hasRole("COACH")
                        .requestMatchers(HttpMethod.POST, "/api/ejercicios", "/api/ejercicios/**").hasRole("COACH")
                        .requestMatchers(HttpMethod.PUT, "/api/**").hasRole("COACH")
                        .requestMatchers(HttpMethod.DELETE, "/api/**").hasRole("COACH")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(o -> o
                        .jwt(j -> j.jwtAuthenticationConverter(convertidorJwt()))
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(respuestas)
                        .accessDeniedHandler(respuestas));
        return http.build();
    }

    /** El claim "rol" (COACH o ALUMNO) se convierte en la autoridad ROLE_COACH o ROLE_ALUMNO. */
    static JwtAuthenticationConverter convertidorJwt() {
        var autoridades = new JwtGrantedAuthoritiesConverter();
        autoridades.setAuthoritiesClaimName(EmisorTokensJwt.CLAIM_ROL);
        autoridades.setAuthorityPrefix("ROLE_");
        var convertidor = new JwtAuthenticationConverter();
        convertidor.setJwtGrantedAuthoritiesConverter(autoridades);
        return convertidor;
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource(PropiedadesGym propiedades) {
        var cors = new CorsConfiguration();
        cors.setAllowedOrigins(propiedades.cors().origenes().stream().map(String::strip).filter(o -> !o.isEmpty()).toList());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Location"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(3600L);
        var fuente = new UrlBasedCorsConfigurationSource();
        fuente.registerCorsConfiguration("/api/**", cors);
        return fuente;
    }
}

