#!/usr/bin/env bash
set -Eeuo pipefail
mkdir -p evidencias
exec > >(tee evidencias/ejecucion.txt) 2>&1
export COMPOSE_PROJECT_NAME=lab8
export JWT_SECRET=clave-ficticia-laboratorio8-con-mas-de-32-bytes
esperar() {
  for i in $(seq 1 90); do
    if curl -fsS http://localhost:8080/api/v1/salud > /dev/null; then return; fi
    sleep 2
  done
  docker logs api 2>/dev/null || docker compose -f backend/compose.yaml logs api
  return 1
}
pglisto() {
  for i in $(seq 1 60); do
    if docker exec pg pg_isready -U postgres; then return; fi
    sleep 1
  done
  return 1
}
set -x
docker version
docker compose version
docker run --rm hello-world
docker run -d -p 8080:80 --name web nginx:alpine
docker ps
docker logs web
docker exec web sh -c 'echo "<h1>Ronald Arturo Chávez</h1>" > /usr/share/nginx/html/index.html'
curl --retry 10 --retry-connrefused http://localhost:8080 | tee evidencias/nginx-modificado.html
docker rm -f web
docker run -d -p 8080:80 --name web nginx:alpine
curl --retry 10 --retry-connrefused http://localhost:8080 | tee evidencias/nginx-original.html
docker rm -f web
docker build --progress=plain -f backend/Dockerfile -t prestamos-api:0.8.0 .
docker run -d -p 8080:8080 --name api -e JWT_SECRET prestamos-api:0.8.0
set +x
esperar
set -x
docker ps
curl --fail -i http://localhost:8080/api/v1/salud
docker exec api whoami
test "$(docker exec api whoami)" = app
docker build --progress=plain -f backend/Dockerfile.simple -t prestamos-api:simple .
docker images prestamos-api
set +x
python - <<'PY'
from pathlib import Path
p=Path('backend/src/main/java/co/edu/unal/gym/infraestructura/web/SaludControlador.java')
s=p.read_text();p.write_text(s.replace('"estado", "UP"', '"estado", "UP", "version", "0.8.0"'))
PY
set -x
docker build --progress=plain -f backend/Dockerfile -t prestamos-api:cache .
git checkout -- backend/src/main/java/co/edu/unal/gym/infraestructura/web/SaludControlador.java
docker rm -f api
docker network create red-lab
docker volume create datos-lab
docker run -d --name pg --network red-lab -e POSTGRES_PASSWORD=clave-lab -v datos-lab:/var/lib/postgresql/data postgres:17
set +x
pglisto
set -x
docker exec pg psql -U postgres -c "CREATE TABLE equipo(id int, nombre text); INSERT INTO equipo VALUES (1, 'Portatil');"
docker rm -f pg
docker run -d --name pg --network red-lab -e POSTGRES_PASSWORD=clave-lab -v datos-lab:/var/lib/postgresql/data postgres:17
set +x
pglisto
set -x
docker exec pg psql -U postgres -c 'SELECT * FROM equipo;'
test "$(docker exec pg psql -U postgres -Atc 'SELECT count(*) FROM equipo;')" = 1
docker run --rm --network red-lab postgres:17 pg_isready -h pg
docker rm -f pg
docker run -d --name pg --network red-lab -e POSTGRES_PASSWORD=clave-lab postgres:17
set +x
pglisto
set -x
docker exec pg psql -U postgres -c "CREATE TABLE equipo(id int, nombre text); INSERT INTO equipo VALUES (1, 'Portatil');"
docker rm -fv pg
docker run -d --name pg --network red-lab -e POSTGRES_PASSWORD=clave-lab postgres:17
set +x
pglisto
set -x
if docker exec pg psql -U postgres -c 'SELECT * FROM equipo;'; then exit 1; fi
docker rm -fv pg
docker volume rm datos-lab
docker network rm red-lab
cp backend/.env.example backend/.env
docker compose -f backend/compose.yaml up -d --build
set +x
esperar
set -x
docker compose -f backend/compose.yaml ps
docker compose -f backend/compose.yaml logs api
set +x
python scripts/lab8/flujo.py
set -x
docker compose -f backend/compose.yaml exec -T db psql -U lab8 -d gym -c 'SELECT id,nombre,grupo FROM ejercicios;'
docker compose -f backend/compose.yaml down
docker compose -f backend/compose.yaml up -d
set +x
esperar
set -x
docker compose -f backend/compose.yaml exec -T db psql -U lab8 -d gym -c 'SELECT id,nombre,grupo FROM ejercicios;'
test "$(docker compose -f backend/compose.yaml exec -T db psql -U lab8 -d gym -Atc 'SELECT count(*) FROM ejercicios;')" = 1
docker compose -f backend/compose.yaml down -v
docker compose -f backend/compose.yaml up -d
set +x
esperar
set -x
docker compose -f backend/compose.yaml exec -T db psql -U lab8 -d gym -c 'SELECT id,nombre,grupo FROM ejercicios;'
test "$(docker compose -f backend/compose.yaml exec -T db psql -U lab8 -d gym -Atc 'SELECT count(*) FROM ejercicios;')" = 0
docker compose -f backend/compose.yaml down -v
