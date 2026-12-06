package co.edu.unal.gym.infraestructura.web;

import co.edu.unal.gym.aplicacion.Acceso;
import co.edu.unal.gym.infraestructura.seguridad.EmisorTokensJwt;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.core.MethodParameter;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Adaptador (GoF Adapter) entre Spring Security y el puerto de aplicación: cualquier controlador puede
 * recibir un parámetro Acceso.Identidad construido únicamente a partir del JWT validado (RN01).
 * Si no hay token válido el valor es null y el servicio responde NO_AUTENTICADO (401).
 */
@Component
public class ResolutorIdentidad implements HandlerMethodArgumentResolver, WebMvcConfigurer {

    @Override
    public boolean supportsParameter(MethodParameter parametro) {
        return Acceso.Identidad.class.equals(parametro.getParameterType());
    }

    @Override
    public Object resolveArgument(MethodParameter parametro, ModelAndViewContainer modelo,
            NativeWebRequest peticion, WebDataBinderFactory binder) {
        return actual();
    }

    public static Acceso.Identidad actual() {
        var autenticacion = SecurityContextHolder.getContext().getAuthentication();
        if (!(autenticacion instanceof JwtAuthenticationToken token)) return null;
        try {
            var id = UUID.fromString(token.getToken().getSubject());
            var rol = Acceso.Rol.valueOf(token.getToken().getClaimAsString(EmisorTokensJwt.CLAIM_ROL));
            return new Acceso.Identidad(id, rol);
        } catch (RuntimeException tokenSinIdentidadValida) {
            return null;
        }
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolutores) {
        resolutores.add(this);
    }
}

