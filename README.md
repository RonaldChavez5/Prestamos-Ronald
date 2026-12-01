# Prestamos-Ronald

Ronald Arturo Chávez  
Ingeniería de Software II · Universidad Nacional de Colombia

## Base del Laboratorio 6

Calculadora de multas: $2.000 por día de retraso, tope de $50.000 y descuento del 50 % para monitores después de aplicar el tope. Ocho casos parametrizados verifican límites y descuento con estructura Arrange, Act, Assert.

| Componente | Herramienta |
| --- | --- |
| Lenguaje | Python 3.12 y 3.13 |
| Pruebas | pytest |
| Cobertura | pytest-cov |
| Empaquetado | build y setuptools |

## Pruebas y cobertura

Desde la raíz del repositorio:

```bash
python -m pip install -r requirements.txt && python -m pytest
```

El comando genera `reportes/pruebas.xml`, `reportes/cobertura.xml` y `reportes/cobertura/index.html`. Falla si la cobertura de líneas baja del 80 %.

## Construcción

```bash
python -m build
```

Genera el paquete wheel y el archivo fuente en `dist/`.
