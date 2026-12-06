package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Fallo;
import jakarta.validation.ConstraintViolationException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

/**
 * Traduce excepciones al formato único de error. Nunca devuelve trazas ni mensajes de librerías:
 * solo textos definidos por el propio sistema. Sirve también para los controladores de alimentación.
 */
@RestControllerAdvice
public class ManejadorErrores {
    private static final Logger LOG = LoggerFactory.getLogger(ManejadorErrores.class);

    @ExceptionHandler(Fallo.class)
    public ResponseEntity<ErrorRespuesta> fallo(Fallo fallo) {
        var estado = switch (fallo.codigo()) {
            case NO_AUTENTICADO -> HttpStatus.UNAUTHORIZED;
            case PROHIBIDO -> HttpStatus.FORBIDDEN;
            case NO_ENCONTRADO -> HttpStatus.NOT_FOUND;
            case CONFLICTO -> HttpStatus.CONFLICT;
        };
        var mensaje = fallo.detalle() != null ? fallo.detalle() : switch (fallo.codigo()) {
            case NO_AUTENTICADO -> "Autenticación requerida";
            case PROHIBIDO -> "Acceso denegado";
            case NO_ENCONTRADO -> "Recurso inexistente";
            case CONFLICTO -> "Conflicto de versión";
        };
        var respuesta = ResponseEntity.status(estado);
        if (estado == HttpStatus.UNAUTHORIZED) respuesta.header(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        return respuesta.body(ErrorRespuesta.de(estado, mensaje));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorRespuesta> cuerpoInvalido(MethodArgumentNotValidException error) {
        var campos = error.getBindingResult().getFieldErrors().stream()
                .map(f -> new ErrorRespuesta.CampoInvalido(f.getField(), f.getDefaultMessage()))
                .toList();
        return invalido(campos);
    }

    @ExceptionHandler(HandlerMethodValidationException.class)
    public ResponseEntity<ErrorRespuesta> parametrosInvalidos(HandlerMethodValidationException error) {
        var campos = error.getAllErrors().stream()
                .map(e -> new ErrorRespuesta.CampoInvalido("parametro", e.getDefaultMessage()))
                .toList();
        return invalido(campos);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ResponseEntity<ErrorRespuesta> restricciones(ConstraintViolationException error) {
        var campos = error.getConstraintViolations().stream()
                .map(v -> new ErrorRespuesta.CampoInvalido(v.getPropertyPath().toString(), v.getMessage()))
                .toList();
        return invalido(campos);
    }

    /** Invariantes del dominio: los mensajes los escribe el propio dominio (campo: regla). */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorRespuesta> dominio(IllegalArgumentException error) {
        var mensaje = error.getMessage() == null ? "Valor inválido" : error.getMessage();
        int separador = mensaje.indexOf(':');
        var campo = separador > 0 ? mensaje.substring(0, separador).strip() : "general";
        var detalle = separador > 0 ? mensaje.substring(separador + 1).strip() : mensaje;
        return invalido(List.of(new ErrorRespuesta.CampoInvalido(campo, detalle)));
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            MissingServletRequestParameterException.class})
    public ResponseEntity<ErrorRespuesta> peticionMalFormada(Exception error) {
        ErrorRespuesta.CampoInvalido detalle;
        if (error instanceof MethodArgumentTypeMismatchException tipo) {
            detalle = new ErrorRespuesta.CampoInvalido(tipo.getName(), "formato inválido");
        } else if (error instanceof MissingServletRequestParameterException faltante) {
            detalle = new ErrorRespuesta.CampoInvalido(faltante.getParameterName(), "obligatorio");
        } else {
            detalle = new ErrorRespuesta.CampoInvalido("cuerpo", "JSON mal formado, tipos incorrectos o campos no permitidos");
        }
        return invalido(List.of(detalle));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErrorRespuesta> tipoNoSoportado() {
        return ResponseEntity.status(HttpStatus.UNSUPPORTED_MEDIA_TYPE)
                .body(ErrorRespuesta.de(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Use application/json"));
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorRespuesta> rutaInexistente() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(ErrorRespuesta.de(HttpStatus.NOT_FOUND, "Recurso inexistente"));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ErrorRespuesta> metodoNoPermitido() {
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED)
                .body(ErrorRespuesta.de(HttpStatus.METHOD_NOT_ALLOWED, "Método no permitido"));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorRespuesta> inesperado(Exception error) {
        LOG.error("Error no controlado", error);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(ErrorRespuesta.de(HttpStatus.INTERNAL_SERVER_ERROR, "Error interno"));
    }

    private static ResponseEntity<ErrorRespuesta> invalido(List<ErrorRespuesta.CampoInvalido> campos) {
        return ResponseEntity.badRequest().body(ErrorRespuesta.de(HttpStatus.BAD_REQUEST, "Datos inválidos", campos));
    }
}

