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

Genera `reportes/pruebas.xml`, `reportes/cobertura.xml` y `reportes/cobertura/index.html`. La cobertura mínima es 80 %.

## Integración continua

Cada push a main y cada pull request ejecutan la matriz `test` con Python 3.12 y 3.13. Ambos checks son obligatorios. El job `build` depende de toda la matriz y publica el artefacto `aplicacion`. Cada variante conserva su reporte, incluso si falla. La caché de pip usa requirements.txt como dependencia.

## Construcción y entrega

```bash
python -m build
```

Genera wheel y fuente en `dist/`. Release valida la versión, ejecuta las pruebas, construye los paquetes y publica una versión con notas automáticas. Se activa al subir una etiqueta `v*` o desde Actions → Release → Run workflow, con `v0.7.0`. La etiqueta debe coincidir con pyproject.toml.

## Laboratorio 8: Docker

Backend del Prototipo 2 copiado de `RonaldChavez5/gym-ingenieria-software-2`, commit `cb24af41b26e01c795b008492f67896e8b2ddf86`. Los cambios de Docker pertenecen únicamente a este repositorio.

Requiere Docker Engine o Docker Desktop con Docker Compose. No requiere instalar Java, Maven ni PostgreSQL.

```bash
git clone https://github.com/RonaldChavez5/Prestamos-Ronald.git
cd Prestamos-Ronald/backend
cp .env.example .env
docker compose up -d --build
docker compose ps
curl -i http://localhost:8080/api/v1/salud
```

En PowerShell, reemplazar `cp` por `Copy-Item`. Los valores de `.env.example` son ficticios y exclusivos de la demostración local. Para otro entorno, reemplazarlos en `.env`.

API: http://localhost:8080. Adminer: http://localhost:8081; sistema PostgreSQL, servidor `db`, base `gym`, usuario y clave definidos en `.env`.

En Postman, importar `api/postman/lab8.postman_collection.json` y ejecutar en orden: salud, inicio de sesión y creación de ejercicio. El token se guarda automáticamente en la colección. En Adminer, consultar la tabla `ejercicios`.

```bash
docker compose down
docker compose up -d
```

El volumen conserva el ejercicio. `docker compose down -v` elimina el volumen y los datos de esta demostración.

### Construcción y comparación

Desde la raíz del repositorio:

```bash
docker build -f backend/Dockerfile -t prestamos-api:0.8.0 .
docker build -f backend/Dockerfile.simple -t prestamos-api:simple .
docker images prestamos-api
```

El contexto de construcción es la raíz para incluir los contratos de `api/`. `.dockerignore` en la raíz excluye `.env`, claves y resultados de compilación.

### Imagen publicada

El workflow `Imagen` prueba el backend y publica en GHCR al subir una etiqueta `v*`. Usa `v0.8.0` y `latest`. Para ejecutar la imagen con H2 en memoria:

```bash
docker run --rm -p 8080:8080 -e JWT_SECRET=clave-ficticia-laboratorio8-con-mas-de-32-bytes ghcr.io/ronaldchavez5/prestamos-ronald:v0.8.0
```

En otra terminal: `curl -i http://localhost:8080/api/v1/salud`.
