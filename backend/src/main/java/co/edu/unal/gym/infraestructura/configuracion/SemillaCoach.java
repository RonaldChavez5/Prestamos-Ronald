package co.edu.unal.gym.infraestructura.configuracion;

import co.edu.unal.gym.aplicacion.ServicioAutenticacion;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Crea la cuenta de coach de la demostración a partir de COACH_EMAIL y COACH_PASSWORD. */
@Component
public class SemillaCoach implements ApplicationRunner {
    private static final Logger LOG = LoggerFactory.getLogger(SemillaCoach.class);

    private final ServicioAutenticacion autenticacion;
    private final PropiedadesGym propiedades;

    public SemillaCoach(ServicioAutenticacion autenticacion, PropiedadesGym propiedades) {
        this.autenticacion = autenticacion;
        this.propiedades = propiedades;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        var coach = propiedades.coach();
        if (coach == null || !coach.configurado()) {
            LOG.warn("COACH_EMAIL y COACH_PASSWORD no están definidos: no habrá cuenta de coach");
            return;
        }
        var usuario = autenticacion.asegurarCoach(coach.nombre(), coach.correo(), coach.clave());
        LOG.info("Cuenta de coach disponible: {}", usuario.correo());
    }
}

