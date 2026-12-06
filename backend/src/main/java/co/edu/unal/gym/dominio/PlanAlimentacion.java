package co.edu.unal.gym.dominio;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public record PlanAlimentacion(UUID id, UUID coachId, UUID alumnoId, String nombre,
        LocalDate inicio, LocalDate fin, List<Comida> comidas, String indicaciones, long version) {
    public PlanAlimentacion {
        Objects.requireNonNull(id);
        Objects.requireNonNull(coachId);
        Objects.requireNonNull(alumnoId);
        nombre = texto(nombre, 100);
        Objects.requireNonNull(inicio);
        Objects.requireNonNull(fin);
        if (fin.isBefore(inicio) || version < 0) throw new IllegalArgumentException("Vigencia o versión inválida");
        comidas = List.copyOf(comidas);
        if (comidas.isEmpty() || comidas.size() > 8) throw new IllegalArgumentException("Entre 1 y 8 comidas");
        var ids = new HashSet<UUID>();
        for (var comida : comidas) {
            if (!ids.add(comida.id())) throw new IllegalArgumentException("Comidas duplicadas");
        }
        indicaciones = Objects.requireNonNull(indicaciones).strip();
        if (indicaciones.length() > 2000) throw new IllegalArgumentException("Indicaciones demasiado extensas");
    }

    static String texto(String valor, int maximo) {
        valor = Objects.requireNonNull(valor).strip();
        if (valor.isEmpty() || valor.length() > maximo) throw new IllegalArgumentException("Texto inválido");
        return valor;
    }

    public record Porcion(String alimento, BigDecimal cantidad, Unidad unidad) {
        public Porcion {
            alimento = texto(alimento, 120);
            Objects.requireNonNull(cantidad);
            Objects.requireNonNull(unidad);
            if (cantidad.signum() <= 0 || cantidad.compareTo(new BigDecimal("10000")) > 0
                    || cantidad.stripTrailingZeros().scale() > 2) {
                throw new IllegalArgumentException("Cantidad positiva, hasta 10000 y con máximo 2 decimales");
            }
        }
    }

    public enum Unidad { GRAMOS, MILILITROS, UNIDADES }

    public record Comida(UUID id, String nombre, LocalTime hora, List<Porcion> porciones) {
        public Comida {
            Objects.requireNonNull(id);
            nombre = texto(nombre, 80);
            Objects.requireNonNull(hora);
            porciones = List.copyOf(porciones);
            if (porciones.isEmpty() || porciones.size() > 20) throw new IllegalArgumentException("Entre 1 y 20 porciones");
        }
    }

    public static final class Builder {
        private final UUID id;
        private final UUID coachId;
        private final UUID alumnoId;
        private String nombre;
        private LocalDate inicio;
        private LocalDate fin;
        private final List<Comida> comidas = new ArrayList<>();
        private String indicaciones = "";
        private long version;

        public Builder(UUID id, UUID coachId, UUID alumnoId) {
            this.id = id;
            this.coachId = coachId;
            this.alumnoId = alumnoId;
        }

        public Builder nombre(String valor) { nombre = valor; return this; }
        public Builder vigencia(LocalDate desde, LocalDate hasta) { inicio = desde; fin = hasta; return this; }
        public Builder comida(Comida valor) { comidas.add(valor); return this; }
        public Builder indicaciones(String valor) { indicaciones = valor; return this; }
        public Builder version(long valor) { version = valor; return this; }
        public PlanAlimentacion build() {
            return new PlanAlimentacion(id, coachId, alumnoId, nombre, inicio, fin, comidas, indicaciones, version);
        }
    }
}

