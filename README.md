# API Cripto: cifrado de imágenes

API REST en **Java 21** (JAX-RS / Jersey 2 sobre **Tomcat 9**) que cifra y descifra imágenes con
**Hill, DES, AES y RSA** y los modos de operación **ECB, CBC y CFB**.
Las imágenes se guardan en **MariaDB sobre Alpine**.

El frontend vive en otro repositorio y consume esta API en `http://localhost:3001/cripto/api`.

---

## Requisitos

Solo necesitas **Docker Desktop** (con Docker Compose). Java, Maven y Tomcat corren dentro de los contenedores,
así que no hace falta instalarlos.

## Levantar el proyecto

```powershell
docker compose up -d --build
```

La primera vez tarda unos minutos porque descarga las imágenes y las dependencias de Maven.

Prueba que funciona:

| Petición | Respuesta esperada |
|---|---|
| `GET http://localhost:3001/cripto/api/hola` | `{"mensaje":"hola cripto"}` |
| `GET http://localhost:3001/cripto/api/estado` | `{"api":"ok","java":"21...","base_datos":"ok","tablas":["imagenes","imagenes_cifradas"]}` |

```powershell
curl.exe http://localhost:3001/cripto/api/hola
```

### Comandos útiles

| Qué | Comando |
|---|---|
| Ver logs de la API | `docker compose logs -f api` |
| Recompilar tras cambiar código Java | `docker compose up -d --build api` |
| Apagar (conserva los datos) | `docker compose down` |
| Apagar y **borrar la base de datos** | `docker compose down -v` |
| Abrir consola SQL | `docker compose exec db mariadb -uroot -proot cripto` |

### Puertos

| Servicio | Contenedor | Desde tu PC |
|---|---|---|
| API (Tomcat) | `cripto_api:8080` | `localhost:3001` (fijo) |
| MariaDB | `cripto_db:3306` | `localhost:3307` (usuario `root`, password `root`, BD `cripto`) |

La API **siempre** queda en el puerto `3001` (el frontend corre en el `3000`). Si el `3001` está ocupado,
libera ese puerto en tu máquina.

Si el puerto `3307` de la BD está ocupado, crea un archivo `.env` junto a `docker-compose.yml`:

```env
DB_PORT=3308
```

### CORS

El frontend (`localhost:3000`) y la API (`localhost:3001`) son **orígenes distintos** para el navegador
porque cambia el puerto. Por eso existe `shared/CorsFilter.java`: sin él, el navegador bloquea las
respuestas de la API aunque todo corra en local.

Puedes conectarte con DBeaver, MySQL Workbench, etc. a `localhost:3307` con root/root.

---

## Estructura

```
api_cripto/
├── docker-compose.yml          # servicios: db (MariaDB Alpine) + api (Tomcat 9 + Java 21)
├── Dockerfile                  # compila el .war con Maven y lo despliega en Tomcat
├── pom.xml                     # dependencias (Jersey, Jackson, driver MariaDB)
├── db/
│   └── init/
│       └── 01_esquema.sql      # tablas: imagenes, imagenes_cifradas
└── src/main/
    ├── webapp/
    │   ├── WEB-INF/web.xml     # Jersey en /api/*
    │   └── META-INF/context.xml# pool de conexiones a la BD (root/root @ db:3306/cripto)
    └── java/cripto/
        ├── routes/             # URL + método HTTP + parámetros. Sin lógica.
        │   ├── HolaRoute.java
        │   └── EstadoRoute.java
        ├── controllers/        # valida la entrada, llama a functions y arma la Response
        │   ├── HolaController.java
        │   └── EstadoController.java
        ├── functions/          # lógica pura: algoritmos, modos, imágenes, consultas SQL
        │   ├── HolaFunctions.java
        │   └── EstadoFunctions.java
        └── shared/             # código común a todos los módulos (DRY)
            ├── BaseDatos.java        # BaseDatos.conexion() -> Connection del pool
            ├── Respuesta.java        # {"mensaje": "..."}
            ├── Respuestas.java       # Respuestas.ok(obj), .mensaje(txt), .error(status, txt)
            ├── JsonConfig.java       # ObjectMapper compartido (fechas, byte[] en Base64)
            ├── ManejadorErrores.java # excepción -> JSON (IllegalArgumentException = 400)
            └── CorsFilter.java       # permite peticiones del frontend (otro puerto)
```

### Flujo de una petición

```
GET /cripto/api/hola
   │
   ▼
routes/HolaRoute          @Path("hola") @GET
   │  controller.saludar()
   ▼
controllers/HolaController  valida y arma la Response con shared/Respuestas
   │  HolaFunctions.saludo()
   ▼
functions/HolaFunctions     lógica sin HTTP -> "hola cripto"
```

### Agregar un endpoint nuevo

1. **Route** en `routes/` con `@Path("...")`. Jersey la detecta sola porque escanea el paquete `cripto.routes`.
2. **Controller** en `controllers/` que reciba los parámetros, valide y regrese un `Response`
   con `Respuestas.ok(...)` o `Respuestas.error(...)`.
3. **Functions** en `functions/` con la lógica (sin nada de `javax.ws.rs`), para poder reutilizarla y probarla.
4. Si algo lo van a usar varios módulos, va en `shared/`.

Para errores de validación basta con `throw new IllegalArgumentException("mensaje")`:
`ManejadorErrores` lo convierte en `400 {"mensaje":"..."}`.

### Rutas base

```
http://localhost:3001 / cripto / api / hola
                        │        │     └─ @Path de la route
                        │        └─ <url-pattern> en WEB-INF/web.xml
                        └─ nombre del .war (<finalName> en pom.xml)
```

---

## Base de datos

- Imagen: `yobasystems/alpine-mariadb` (MariaDB 11 sobre Alpine, compatible con MySQL).
- Usuario `root`, password `root`, base de datos `cripto`.
- Los datos se guardan en el volumen `cripto_db_data`, así que sobreviven a `docker compose down`.
- `max_allowed_packet = 256M` para poder guardar imágenes en `LONGBLOB`.

### Tablas

| Tabla | Para qué |
|---|---|
| `imagenes` | Imágenes **sin cifrar**: la original que se sube (`origen='ORIGINAL'`) y la recuperada al descifrar (`origen='DESCIFRADA'`). Guarda nombre, formato, ancho, alto, tamaño en bytes y el archivo. |
| `imagenes_cifradas` | Bytes **cifrados** más lo necesario para descifrar: algoritmo, modo, IV, formato original y dimensiones. La **llave no se guarda**. |

### ¿Cómo agrego o cambio tablas?

Los scripts de `db/init/` **solo se ejecutan la primera vez**, cuando el volumen está vacío.

**Opción A: proyecto nuevo o sin datos importantes (la más simple).** Edita o agrega un `.sql` en `db/init/`
(se ejecutan en orden alfabético: `01_...`, `02_...`) y recrea la BD:

```powershell
docker compose down -v
```
```powershell
docker compose up -d
```

**Opción B: conservar los datos.** Crea el script (por ejemplo `db/init/02_nueva_tabla.sql`) para que
los demás lo tengan al clonar, y ejecútalo en la BD que ya está corriendo:

```powershell
Get-Content db\init\02_nueva_tabla.sql | docker compose exec -T db mariadb -uroot -proot cripto
```

(En Git Bash, Linux o macOS: `docker compose exec -T db mariadb -uroot -proot cripto < db/init/02_nueva_tabla.sql`.)

Usa `CREATE TABLE IF NOT EXISTS` para que el script se pueda ejecutar más de una vez sin error.

---

## Notas

- Se usa **Tomcat 9** porque el código base usa `javax.ws.rs` (Jersey 2). Tomcat 10+ requiere `jakarta.*`.
- Las imágenes (`byte[]`) viajan en JSON como **Base64**, igual que la foto en el código base del profesor.
- CORS está abierto (`*`) porque todo corre en local.
