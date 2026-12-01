# Prestamos-Ronald

[![CI](https://github.com/RonaldChavez5/Prestamos-Ronald/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/RonaldChavez5/Prestamos-Ronald/actions/workflows/ci.yml)

Ronald Arturo Chávez

## Base del Laboratorio 6

Calculadora de multas: $2.000 por día de retraso, tope de $50.000 y descuento del 50 % para monitores después de aplicar el tope. Ocho casos parametrizados verifican límites y descuento con estructura Arrange, Act, Assert.

## Pruebas y cobertura

Python 3.12 o 3.13. Desde la raíz del repositorio:

```bash
python -m pip install -r requirements.txt && python -m pytest
```

El comando genera `reportes/pruebas.xml`, `reportes/cobertura.xml` y `reportes/cobertura/index.html`. La cobertura mínima es 80 %.

## Integración continua

Cada push a main y cada pull request ejecutan pruebas con Python 3.12 y 3.13. El check obligatorio `test` exige que ambas variantes pasen; después se ejecuta `build`. Cada variante conserva sus reportes y build publica el artefacto `aplicacion`. La caché de pip usa requirements.txt como dependencia.

## Construcción y entrega

```bash
python -m build
```

Genera wheel y fuente en `dist/`. Release valida la versión, ejecuta pruebas, construye los paquetes y publica una versión con notas automáticas. Se activa al subir una etiqueta `v*` o desde Actions → Release → Run workflow, con `v0.7.0`. La etiqueta debe coincidir con pyproject.toml.
