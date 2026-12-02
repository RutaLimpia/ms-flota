# RutaLimpia - Servicio de Flota

[![CI/CD](https://github.com/RutaLimpia/ms-flota/actions/workflows/ci-cd.yml/badge.svg)](https://github.com/RutaLimpia/ms-flota/actions/workflows/ci-cd.yml)

Administra los camiones, su disponibilidad y su capacidad. Puerto 8083. Base de datos: `db_flota` (MySQL).

## Modelo de capacidad

| Campo | Significado |
|---|---|
| `capacidad` | Retiros que el camión puede tener asignados a la vez. Obligatoria y mayor que 0. |
| `asignados` | Retiros asignados y aún pendientes. Parte en 0; solo lo cambian `reservar` y `liberar`. |
| `disponible` | Camión **en servicio**. Lo enciende o apaga administración; no cambia al reservar. |

Un camión puede recibir retiros si `disponible = true` y `asignados < capacidad`.

- **Reservar** suma 1 cuando se le asigna un retiro. **Liberar** resta 1 cuando el retiro se cierra (lo hace Rutas al registrar el resultado) o cuando la asignación falla después de reservar (la Lambda).
- Ambas operaciones son un único `UPDATE` con su condición, por lo que son **atómicas**: con varias réplicas no se supera la capacidad ni queda un valor negativo.
- Sacar un camión de servicio no borra sus retiros: se pueden seguir liberando.
- `liberar` no identifica el retiro: quien llama debe evitar repetirlo (Rutas guarda `camionLiberado` en la parada).

La columna `asignados` se agrega sola (`ddl-auto=update`) con valor por defecto 0, así que las filas anteriores quedan en 0.

## Endpoints

Ningún endpoint de este servicio se publica en API Gateway. Los consumen la Lambda de asignación y Rutas por red privada.

| Método | Ruta | Uso |
|---|---|---|
| POST | `/v1/flota/camiones` | Registrar camión (`{patente, capacidad, conductorId, disponible}`). **400** si `capacidad` falta o no es mayor que 0. `asignados` siempre parte en 0. Administración. |
| GET | `/v1/flota/camiones` | Listar camiones. |
| GET | `/v1/flota/camiones/disponibles` | Camiones en servicio y con capacidad libre. Lo usa la Lambda de asignación. |
| PUT | `/v1/flota/camiones/{id}/disponibilidad` | Body: `{disponible: true\|false}`. Pone el camión en servicio o lo saca. |
| POST | `/v1/flota/camiones/{id}/reservar` | Suma un retiro: **200** si reservó; **409** si está fuera de servicio, lleno o no existe. Lo usa la Lambda de asignación. |
| POST | `/v1/flota/camiones/{id}/liberar` | Resta un retiro: **200** si liberó; **409** si no había nada que liberar (o no existe). Lo usan Rutas y la Lambda de asignación. |
| GET | `/v1/flota/version` | Commit con el que se construyó la imagen (`{servicio, descripcion, commit}`), tomado de `GIT_SHA`. Interno: no está publicado en API Gateway. Sirve para comprobar qué versión corre en el Swarm tras un push. |

## Ejecutar

```
mvn spring-boot:run   # desde la carpeta ms-flota
```

## Pruebas

```
mvn test
```

## Docker

Requiere Docker en ejecución, con BuildKit (activo por defecto desde Docker 23). Los comandos usan la red `rutalimpia-net` y el contenedor `mysql-rl`, compartidos con los demás microservicios.

Preparar la red y MySQL (una sola vez):

```
docker network create rutalimpia-net
docker run -d --name mysql-rl --network rutalimpia-net -e MYSQL_ROOT_PASSWORD=root -p 3308:3306 mysql:8.4
```

Construir y ejecutar (esperar antes a que MySQL acepte conexiones):

```
docker build -t rutalimpia/flota:1.0 .
docker run -d --name flota --network rutalimpia-net -p 8083:8083 -e DB_URL="jdbc:mysql://mysql-rl:3306/db_flota?createDatabaseIfNotExist=true" -e DB_USER=root -e DB_PASSWORD=root rutalimpia/flota:1.0
```

Comprobar el estado:

```
curl http://localhost:8083/actuator/health
docker ps   # la columna STATUS debe mostrar (healthy)
```

La clave `root` es solo para pruebas locales.

### Variables de entorno

| Variable | Valor por defecto | Uso |
|---|---|---|
| `PORT` | `8083` | Puerto HTTP. El `HEALTHCHECK` usa el mismo valor. Si se cambia, ajustar también `-p` (por ejemplo `-e PORT=9090 -p 9090:9090`). |
| `DB_URL` | `jdbc:mysql://localhost:3307/db_flota?createDatabaseIfNotExist=true` | URL JDBC. En contenedor se debe definir, porque `localhost` es el propio contenedor. |
| `DB_USER` | `root` | Usuario de la base de datos. |
| `DB_PASSWORD` | secret `db_password`; si no existe, vacío | Clave de la base de datos. |
| `SHOW_SQL` | `false` | Muestra en el log las sentencias SQL. |

La imagen define además `JAVA_TOOL_OPTIONS` (por defecto `-XX:MaxRAMPercentage=75`), que la JVM lee automáticamente. Al redefinirla con `-e` se reemplaza el valor completo.

### Docker secrets (Swarm)

La aplicación carga como propiedades los archivos de `/run/secrets/` (`spring.config.import=optional:configtree:/run/secrets/`). La clave se resuelve en este orden:

1. Variable de entorno `DB_PASSWORD`.
2. Archivo `/run/secrets/db_password`.
3. Vacío.

En Swarm, crear el secret, asociarlo al servicio (`--secret db_password`) y **no** definir `DB_PASSWORD`, porque tiene prioridad:

```
printf '%s' '<clave>' | docker secret create db_password -
```

### Buenas prácticas del Dockerfile

- **Multi-stage:** Maven y el JDK quedan en la etapa de build; la imagen final solo lleva el JRE y la aplicación.
- **Caché de dependencias:** `pom.xml` se copia y resuelve (`dependency:go-offline`) antes que `src`, así un cambio de código reutiliza esa capa. Además, `RUN --mount=type=cache` conserva el repositorio de Maven entre builds sin incluirlo en la imagen.
- **Imágenes reproducibles:** las dos imágenes base están fijadas por digest.
- **Capas de Spring Boot:** el jar se extrae en `dependencies`, `spring-boot-loader`, `snapshot-dependencies` y `application`. Al cambiar el código solo se vuelve a publicar la última, que es pequeña.
- **JRE Alpine:** `eclipse-temurin:21-jre-alpine` reduce el tamaño y la superficie de ataque.
- **Usuario no root:** el proceso corre como `spring`, sin permiso de escritura sobre `/app`.
- **Healthcheck:** consulta `/actuator/health` en el puerto `PORT`; Actuator expone solo `health` e `info`.
- **Apagado ordenado:** el `ENTRYPOINT` está en forma exec, sin shell, por lo que `java` es el PID 1 y recibe `SIGTERM`.
- **Memoria:** `MaxRAMPercentage=75` limita el heap según la memoria del contenedor.
- **Contexto reducido:** `.dockerignore` deja fuera `target/`, `.git/` y archivos del IDE.
- **Metadatos:** etiquetas OCI `title`, `description` y `source`.

Los tests no se ejecutan al construir la imagen (`-DskipTests`); corresponden al pipeline.

### Actualizar las imágenes base

Al estar fijadas por digest, no reciben parches solas. Para actualizarlas, descargar el tag, obtener el digest y reemplazarlo en el `FROM` correspondiente:

```
docker pull eclipse-temurin:21-jre-alpine
docker inspect --format "{{index .RepoDigests 0}}" eclipse-temurin:21-jre-alpine
```

Para la etapa de build, repetir con `maven:3.9-eclipse-temurin-21`.

Los paquetes de Alpine de la imagen final se actualizan al construir (`RUN apk upgrade --no-cache`): el digest fija la imagen base, no sus paquetes. Se agregó porque el escaneo de ECR marcó `zlib` (CRITICAL) y `openssl` (HIGH) en la imagen base fijada, cuando Alpine ya publicaba las versiones corregidas (`zlib 1.4-r0` y `openssl 3.5.10-r0`, que son las que trae la imagen). A cambio, dos construcciones del mismo código pueden diferir si Alpine publica paquetes nuevos entre una y otra.

## CI/CD

Pipeline: [`.github/workflows/ci-cd.yml`](.github/workflows/ci-cd.yml). Se ejecuta con cada push a `main` (salvo que solo cambien archivos `.md`) o a mano desde la pestaña Actions. Despliega **solo este servicio**, sin tocar a los demás.

```
 push a main
     │
     ▼
 ┌────────────────┐    ┌──────────────────────┐    ┌────────────────────────────────┐
 │ test           │───►│ build-push           │───►│ deploy                         │
 │ mvn verify     │    │ imagen → ECR         │    │ swarm-actualizar-servicio.sh   │
 │ reportes       │    │ tag = SHA del commit │    │ lock · espera · health         │
 │ surefire       │    │ escaneo de ECR       │    │ rollback automático            │
 └────────────────┘    └──────────────────────┘    │ tag desplegado → SSM           │
                                                   └────────────────────────────────┘
```

| Etapa | Qué hace |
|---|---|
| `test` | `mvn -B verify` con Java 21. Publica los reportes de surefire como artefacto y un resumen de pruebas (ejecutadas, fallidas y omitidas). |
| `build-push` | Construye la imagen (`linux/amd64`, caché de GitHub Actions) y la sube a ECR (`rutalimpia/flota`) con el **SHA completo del commit** y `latest`, con la etiqueta `org.opencontainers.image.revision`. Espera el escaneo de ECR y resume los hallazgos por severidad. |
| `deploy` | Descarga los scripts de [`infraestructura`](https://github.com/RutaLimpia/infraestructura) y ejecuta `swarm-actualizar-servicio.sh flota <sha>`: lock para que dos despliegues no choquen, `docker service update` con `start-first`, espera, comprobación de `/actuator/health` y registro del tag en `/rutalimpia/tag/flota`. Se ejecuta en el entorno `dev` de GitHub, que muestra la URL del API. |

- **Credenciales de AWS:** los secrets `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` y `AWS_SESSION_TOKEN` son de la organización y **cambian en cada sesión del Learner Lab**. Al iniciar el lab, desde `infraestructura`: `bash aws/actualizar-credenciales-github.sh`. Sin el lab encendido y los secrets al día, el pipeline falla.
- **Trazabilidad:** del commit a la imagen (tag = SHA), de la imagen al commit (etiqueta OCI) y de ambos a lo que corre en el Swarm (`aws ssm get-parameter --name /rutalimpia/tag/flota`). Cada ejecución deja un resumen con el servicio, el tag, el commit, la imagen y las réplicas.
- **Escaneo de ECR:** los hallazgos CRITICAL se muestran como advertencia visible, pero **no bloquean** el pipeline (decisión documentada en el workflow y en el README de infraestructura).
- **Si la actualización falla:** Swarm revierte solo, el job termina en error y `/rutalimpia/tag/flota` conserva la versión anterior. Para volver a una versión: `bash aws/swarm-actualizar-servicio.sh flota <tag anterior>`.
