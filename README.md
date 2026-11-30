# RutaLimpia - Servicio de Flota

Administra los camiones y su disponibilidad. Puerto 8083. Base de datos: `db_flota` (MySQL).

## Endpoints

Ningún endpoint de este servicio se publica en API Gateway. Los consume la Lambda de asignación por red privada (ALB interno).

| Método | Ruta | Uso |
|---|---|---|
| POST | `/v1/flota/camiones` | Registrar camión (`{patente, capacidad, conductorId, disponible}`). Administración. |
| GET | `/v1/flota/camiones` | Listar camiones. |
| GET | `/v1/flota/camiones/disponibles` | Camiones disponibles. Lo usa la Lambda de asignación. |
| PUT | `/v1/flota/camiones/{id}/disponibilidad` | Body: `{disponible: true\|false}`. |
| POST | `/v1/flota/camiones/{id}/reservar` | Reserva atómica: **200** si estaba disponible y queda reservado, **409** si ya no lo estaba. Lo usa la Lambda de asignación. |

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
