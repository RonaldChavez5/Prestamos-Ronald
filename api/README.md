# Contrato API

Swagger UI en ejecución: <http://localhost:8080/swagger-ui.html>.

El contrato principal es [openapi.yaml](openapi.yaml): OpenAPI 3.0.3, 24 operaciones, autenticación bearerAuth, ejemplos y errores 400, 401, 403, 404 y 409. Los contratos por módulo se conservan como referencia.

## Acceso, alumnos y rutinas

| Método | Ruta relativa a /api | Rol |
|---|---|---|
| POST | /auth/registro | Público (crea ALUMNO) |
| POST | /auth/login | Público |
| GET | /auth/yo | COACH o ALUMNO |
| GET | /alumnos | COACH |
| POST | /alumnos/asignaciones | COACH |
| GET | /alumnos/{alumnoId} | COACH |
| DELETE | /alumnos/{alumnoId}/asignacion | COACH |
| POST | /ejercicios | COACH |
| GET | /ejercicios | COACH |
| GET | /ejercicios/{ejercicioId} | COACH dueño o ALUMNO con el ejercicio en su rutina |
| POST | /alumnos/{alumnoId}/rutinas | COACH |
| GET | /alumnos/{alumnoId}/rutinas | COACH |
| GET | /alumno/rutinas | ALUMNO (exclusivo) |
| GET | /rutinas/{rutinaId} | COACH o ALUMNO autorizado |
| PUT | /rutinas/{rutinaId} | COACH |
| DELETE | /rutinas/{rutinaId}?version= | COACH |

## Alimentación y contenido

| Método | Ruta relativa a /api | Rol |
|---|---|---|
| POST | /alumnos/{alumnoId}/planes | COACH |
| GET | /alumnos/{alumnoId}/planes | COACH |
| GET | /alumno/planes | ALUMNO |
| GET | /planes/{planId} | COACH o ALUMNO autorizado |
| PUT | /planes/{planId} | COACH |
| DELETE | /planes/{planId} | COACH |
| GET | /ejercicios/{ejercicioId}/contenido | COACH o ALUMNO autorizado |
| PUT | /ejercicios/{ejercicioId}/contenido | COACH |

## Postman

Importar [gym.postman_collection.json](postman/gym.postman_collection.json). Incluye 67 peticiones en seis carpetas: Acceso, Alumnos, Ejercicios, Rutinas, Alimentación y Contenido.

1. Arrancar el backend siguiendo [backend](../backend/README.md).
2. Ajustar `baseUrl`, `coachCorreo` y `coachClave` a la instancia y sus variables `COACH_*`.
3. Ejecutar todas las carpetas en orden en Collection Runner. Cada corrida registra un alumno nuevo; los identificadores y tokens se capturan automáticamente.

La ejecución comprueba login, CRUD de ambos recursos, errores de validación, autenticación, rol, pertenencia y versión. El contenido se consulta antes y después de asignar una rutina y tras revocar la relación con el coach.

También se puede ejecutar con Newman:

```sh
npx newman run api/postman/gym.postman_collection.json --env-var coachCorreo=coach@gym.local --env-var coachClave=CLAVE_DE_DEMO
```

La colección de acceso y rutinas original se conserva para ejecutar ese módulo por separado.

