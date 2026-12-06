import json
import urllib.request


def enviar(ruta, datos, token=None):
    cabeceras = {'Content-Type': 'application/json'}
    if token:
        cabeceras['Authorization'] = 'Bearer ' + token
    req = urllib.request.Request('http://localhost:8080' + ruta,
                                 data=json.dumps(datos).encode(), headers=cabeceras)
    with urllib.request.urlopen(req) as r:
        return r.status, json.load(r)


estado, sesion = enviar('/api/auth/login', {'correo': 'ronald@lab8.test', 'clave': 'CoachFicticio123'})
assert estado == 200
print('POST /api/auth/login ->', estado)
print(json.dumps({k: v for k, v in sesion.items() if k != 'accessToken'}, ensure_ascii=False))
estado, recurso = enviar('/api/ejercicios', {'nombre': 'Sentadilla laboratorio 8', 'grupo': 'PIERNAS'}, sesion['accessToken'])
assert estado == 201
print('POST /api/ejercicios ->', estado)
print(json.dumps(recurso, ensure_ascii=False))
