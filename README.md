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
