package co.edu.unal.gym.infraestructura.seguridad;

import co.edu.unal.gym.infraestructura.web.ErrorRespuesta;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/**
 * Separa 401 (sin token, token inválido o vencido) de 403 (token válido, rol insuficiente)
 * con el mismo formato de error que el resto de la API.
 */
@Component
public class RespuestasSeguridad implements AuthenticationEntryPoint, AccessDeniedHandler {
    private final ObjectMapper json;

    public RespuestasSeguridad(ObjectMapper json) {
        this.json = json;
    }

    @Override
    public void commence(HttpServletRequest peticion, HttpServletResponse respuesta, AuthenticationException error)
            throws IOException {
        respuesta.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        escribir(respuesta, HttpStatus.UNAUTHORIZED, ErrorRespuesta.de(HttpStatus.UNAUTHORIZED, "Autenticación requerida"));
    }

    @Override
    public void handle(HttpServletRequest peticion, HttpServletResponse respuesta, AccessDeniedException error)
            throws IOException {
        escribir(respuesta, HttpStatus.FORBIDDEN, ErrorRespuesta.de(HttpStatus.FORBIDDEN, "Acceso denegado"));
    }

    private void escribir(HttpServletResponse respuesta, HttpStatus estado, ErrorRespuesta cuerpo) throws IOException {
        respuesta.setStatus(estado.value());
        respuesta.setContentType(MediaType.APPLICATION_JSON_VALUE);
        respuesta.setCharacterEncoding("UTF-8");
        json.writeValue(respuesta.getOutputStream(), cuerpo);
    }
}

