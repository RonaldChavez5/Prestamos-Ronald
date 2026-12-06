package co.edu.unal.gym.infraestructura.seguridad;

import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;

/** Adaptador del puerto Claves con BCrypt (costo 12, sal aleatoria por clave). */
@Component
public class CifradorBCrypt implements ServicioAutenticacion.Claves {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(12);

    @Override
    public String cifrar(String clave) {
        return encoder.encode(clave);
    }

    @Override
    public boolean coincide(String clave, String hash) {
        return encoder.matches(clave, hash);
    }
}

