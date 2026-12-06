package co.edu.unal.gym.infraestructura.web;

import java.util.List;
import org.springframework.http.HttpStatus;

/** Formato único de error acordado en el contrato: codigo, mensaje y campos. */
public record ErrorRespuesta(String codigo, String mensaje, List<CampoInvalido> campos) {

    public record CampoInvalido(String campo, String mensaje) { }

    public ErrorRespuesta {
        campos = campos == null ? List.of() : List.copyOf(campos);
    }

    public static ErrorRespuesta de(HttpStatus estado, String mensaje) {
        return new ErrorRespuesta(String.valueOf(estado.value()), mensaje, List.of());
    }

    public static ErrorRespuesta de(HttpStatus estado, String mensaje, List<CampoInvalido> campos) {
        return new ErrorRespuesta(String.valueOf(estado.value()), mensaje, campos);
    }
}

