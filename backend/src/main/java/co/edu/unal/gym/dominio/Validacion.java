package co.edu.unal.gym.dominio;

import java.util.Objects;

/** Reglas de validación compartidas por los agregados de acceso y entrenamiento. */
final class Validacion {
    private Validacion() { }

    static String texto(String valor, int maximo, String campo) {
        valor = Objects.requireNonNull(valor, campo).strip();
        if (valor.isEmpty() || valor.length() > maximo) {
            throw new IllegalArgumentException(campo + ": entre 1 y " + maximo + " caracteres");
        }
        return valor;
    }

    static String textoOpcional(String valor, int maximo, String campo) {
        valor = valor == null ? "" : valor.strip();
        if (valor.length() > maximo) {
            throw new IllegalArgumentException(campo + ": máximo " + maximo + " caracteres");
        }
        return valor;
    }

    static int rango(int valor, int minimo, int maximo, String campo) {
        if (valor < minimo || valor > maximo) {
            throw new IllegalArgumentException(campo + ": entre " + minimo + " y " + maximo);
        }
        return valor;
    }
}

