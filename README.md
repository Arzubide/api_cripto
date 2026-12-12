# API Cripto: cifrado de imágenes

API REST en **Java 21** (JAX-RS / Jersey 2 sobre **Tomcat 9**) que cifra y descifra imágenes con
**Hill, DES, AES y RSA** y los modos de operación **ECB, CBC y CFB**.
Las imágenes se guardan en **MySQL 8.4**.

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
| Abrir consola SQL | `docker compose exec db mysql -uroot -proot cripto` |

### Puertos

| Servicio | Contenedor | Desde tu PC |
|---|---|---|
| API (Tomcat) | `cripto_api:8080` | `localhost:3001` (fijo) |
| MySQL | `cripto_db:3306` | `localhost:3307` (usuario `root`, password `root`, BD `cripto`) |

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
├── docker-compose.yml          # servicios: db (MySQL 8.4) + api (Tomcat 9 + Java 21)
├── Dockerfile                  # compila el .war con Maven y lo despliega en Tomcat
├── pom.xml                     # dependencias (Jersey, Jackson, driver MySQL)
├── postman/
│   └── api_cripto.postman_collection.json   # colección para importar en Postman
├── docs/
│   └── aes_ecb_cbc_cfb.png      # comparación visual de los modos de AES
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
        │   ├── EstadoRoute.java
        │   └── AESRoute.java
        ├── controllers/        # valida la entrada, llama a functions y arma la Response
        │   ├── HolaController.java
        │   ├── EstadoController.java
        │   └── AESController.java
        ├── functions/          # lógica pura: algoritmos, modos, imágenes, consultas SQL
        │   ├── algorithms/
        │   │   ├── Cifrador.java       # interfaz que implementa cada algoritmo
        │   │   ├── Modo.java           # ECB, CBC, CFB
        │   │   └── AES.java
        │   ├── CifradoImagenFunctions.java  # flujo común cifrar/descifrar imagen (cualquier algoritmo)
        │   ├── ImagenFunctions.java         # leer imagen, dimensiones, RGB, imagen <-> bytes
        │   ├── ImagenesBDFunctions.java     # INSERT/SELECT de imagenes e imagenes_cifradas
        │   ├── HolaFunctions.java
        │   └── EstadoFunctions.java
        └── shared/             # código común a todos los módulos (DRY)
            ├── modelos/              # JSON de entrada/salida (PeticionCifrado, ResultadoCifrado...)
            ├── BaseDatos.java        # BaseDatos.conexion() -> Connection del pool
            ├── Base64Util.java       # Base64 <-> bytes (acepta "data:image/png;base64,...")
            ├── Respuesta.java        # {"mensaje": "..."}
            ├── Respuestas.java       # Respuestas.ok(obj), .mensaje(txt), .error(status, txt)
            ├── JsonConfig.java       # ObjectMapper compartido (fechas, sin límite de tamaño de texto)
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

## Endpoints

Base: `http://localhost:3001/cripto/api`

| Método | Ruta | Descripción |
|---|---|---|
| GET | `/hola` | `{"mensaje":"hola cripto"}` |
| GET | `/estado` | Estado de la API y la BD |
| POST | `/aes/cifrar?modo=ECB\|CBC\|CFB` | Cifra una imagen con AES en el modo elegido |
| POST | `/aes/descifrar` | Descifra una imagen cifrada con AES (el modo se toma de la BD) |

El modo solo se elige al **cifrar**. Al descifrar, la API lo toma de `imagenes_cifradas`, junto con el IV,
así nunca se descifra con un modo distinto.

---

## AES

Implementación: [`functions/algorithms/AES.java`](src/main/java/cripto/functions/algorithms/AES.java),
basada en `EjemploAES.java` (que cifraba texto) usando `javax.crypto.Cipher`.

- Bloque: 16 bytes (128 bits).
- **Llave fija** AES-256 (32 bytes), definida en `AES.LLAVE_BASE64`. El cliente no envía ni recibe llaves.
- Lo que se cifra son los **píxeles** (secuencia `R,G,B,R,G,B,...`), no el archivo. Así la imagen
  cifrada se puede ver y se nota la diferencia entre modos.

### Modos de operación

| | ECB | CBC | CFB |
|---|---|---|---|
| Fórmula | `Cᵢ = E(Pᵢ)` | `Cᵢ = E(Pᵢ ⊕ Cᵢ₋₁)`, `C₀ = IV` | `Cᵢ = Pᵢ ⊕ E(Cᵢ₋₁)`, `C₀ = IV` |
| `Cipher.getInstance(...)` | `AES/ECB/PKCS5Padding` | `AES/CBC/PKCS5Padding` | `AES/CFB/NoPadding` |
| IV | no | 16 bytes aleatorios | 16 bytes aleatorios |
| Relleno | PKCS#5 | PKCS#5 | ninguno (funciona como cifrador de flujo) |
| Tamaño cifrado | `bytes_rgb` + 1 a 16 | `bytes_rgb` + 1 a 16 | igual a `bytes_rgb` |
| ¿Se ven los contornos? | **sí**: bloques iguales dan cifrados iguales | no | no |
| Datos cifrados con otra llave | error 400 (el relleno no cuadra) | error 400 (el relleno no cuadra) | **no hay error**: regresa una imagen de ruido |

La imagen de prueba cifrada con cada modo (de izquierda a derecha: ECB, CBC y CFB):

![AES ECB vs CBC vs CFB](docs/aes_ecb_cbc_cfb.png)

- El **IV** lo genera la API con `SecureRandom`, se guarda en `imagenes_cifradas.iv` y se regresa en la
  respuesta (Base64). No es secreto, pero cambia en cada cifrado. Por eso, como la llave es fija,
  cifrar la misma imagen dos veces en **ECB da siempre el mismo resultado**, y en CBC o CFB da resultados
  distintos.
- En **CFB** no hay relleno que verificar, así que si los datos se cifraron con otra llave AES no puede
  saberlo y "descifra" a ruido. Es una propiedad del modo, no un error de la API.

### Llave fija

Todas las imágenes se cifran y descifran con la misma llave AES-256, escrita en el código:

```java
// functions/algorithms/AES.java
public static final String LLAVE_BASE64 = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";
```

| Formato | Valor |
|---|---|
| Base64 | `AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=` |
| Hexadecimal | `000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f` |
| Tamaño | 32 bytes = 256 bits (AES-256) |

- La API no genera llaves y el cliente no manda ninguna: para descifrar basta con el `id_cifrada`.
- La llave no se guarda en la BD; vive solo en `AES.java`.
- Para cambiarla, edita `LLAVE_BASE64` (debe medir 16, 24 o 32 bytes) y recompila con
  `docker compose up -d --build api`. Las imágenes cifradas con la llave anterior dejarán de descifrarse.
- Es una decisión para simplificar el proyecto escolar. En un sistema real la llave no va en el código.

### Cifrado paso a paso: dónde está cada paso

`CifradoImagenFunctions.cifrar()` es quien coordina los pasos 3 a 13.

| # | Paso | Archivo | Método |
|---|---|---|---|
| 1 | Recibir `POST /aes/cifrar?modo=...` | `routes/AESRoute.java` | `cifrar()` |
| 2 | Validar que venga la imagen y convertir `?modo=` en `Modo` | `controllers/AESController.java`, `functions/algorithms/Modo.java` | `cifrar()`, `Modo.desde()` |
| 3 | Validar que AES soporte el modo | `functions/CifradoImagenFunctions.java` | `validarModo()` |
| 4 | Base64 → bytes del archivo | `shared/Base64Util.java` | `decodificar()` |
| 5 | Leer la imagen y detectar su formato real (BMP, PNG, JPG, JPEG) | `functions/ImagenFunctions.java` | `leer()` |
| 6 | Dimensiones y tamaño del archivo en bytes | `functions/ImagenFunctions.java` | `leer()` (record `Imagen`), `info()` |
| 7 | Componentes RGB de los píxeles (`muestra_rgb`) | `functions/ImagenFunctions.java`, `shared/modelos/PixelRGB.java` | `muestraRGB()` |
| 8 | IV aleatorio de 16 bytes (solo CBC y CFB) | `functions/CifradoImagenFunctions.java` | `aleatorio()` |
| 9 | Píxeles → secuencia de bytes `R,G,B,...` | `functions/ImagenFunctions.java` | `aBytesRGB()` |
| 10 | **Cifrar** con AES (llave fija) en el modo elegido | `functions/algorithms/AES.java` | `cifrar()` → `crear()` + `transformacion()` |
| 11 | Imagen para ver el cifrado: los primeros `ancho×alto×3` bytes cifrados como píxeles, en PNG | `functions/ImagenFunctions.java` | `desdeBytesRGB()`, `codificar()` |
| 12 | Guardar la original (`imagenes`) y la cifrada (`imagenes_cifradas`) en una transacción | `functions/ImagenesBDFunctions.java` | `guardarCifrado()` |
| 13 | Armar la respuesta (exporta `datos_cifrados` e `imagen_cifrada`) | `shared/modelos/ResultadoCifrado.java`, `shared/Respuestas.java` | `Respuestas.ok()` |

### Descifrado paso a paso: dónde está cada paso

`CifradoImagenFunctions.descifrar()` es quien coordina los pasos 3 a 11.

| # | Paso | Archivo | Método |
|---|---|---|---|
| 1 | Recibir `POST /aes/descifrar` | `routes/AESRoute.java` | `descifrar()` |
| 2 | Validar que venga `id_cifrada` | `controllers/AESController.java` | `descifrar()` |
| 3 | Buscar el registro en `imagenes_cifradas` (datos, modo, IV, ancho, alto, formato) | `functions/ImagenesBDFunctions.java` | `obtenerCifrada()` |
| 4 | Validar que la imagen se haya cifrado con AES | `functions/CifradoImagenFunctions.java` | `descifrar()` |
| 5 | **Tomar el modo de la BD** y validar que AES lo soporte | `functions/CifradoImagenFunctions.java` | `descifrar()`, `validarModo()` |
| 6 | **Descifrar** con AES (llave fija) usando el modo y el IV guardados | `functions/algorithms/AES.java` | `descifrar()` → `crear()` |
| 7 | Comprobar que salgan exactamente `ancho×alto×3` bytes | `functions/CifradoImagenFunctions.java` | `descifrar()` |
| 8 | Secuencia `R,G,B,...` → imagen | `functions/ImagenFunctions.java` | `desdeBytesRGB()` |
| 9 | Elegir el formato sin pérdida y codificar (BMP→BMP, PNG→PNG, JPG/JPEG→PNG) | `functions/ImagenFunctions.java` | `formatoSinPerdida()`, `codificar()` |
| 10 | Guardar la imagen recuperada en `imagenes` con `origen='DESCIFRADA'` | `functions/ImagenesBDFunctions.java` | `guardarImagen()` |
| 11 | Armar la respuesta | `shared/modelos/ResultadoDescifrado.java`, `shared/Respuestas.java` | `Respuestas.ok()` |

> La imagen recuperada de un **JPG/JPEG** se entrega como **PNG**: los píxeles son exactamente los
> originales, pero volver a comprimir en JPG los alteraría. BMP y PNG se entregan en su mismo formato.
> El canal alfa (transparencia) no se cifra: solo R, G y B.

### POST `/aes/cifrar?modo=ECB|CBC|CFB`

```
POST http://localhost:3001/cripto/api/aes/cifrar?modo=CBC
```

Cuerpo:

```json
{
  "nombre": "gato.png",
  "imagen": "iVBORw0KGgoAAAANSUhEUgAA..."
}
```

| Campo | Obligatorio | Descripción |
|---|---|---|
| `?modo=` | sí | `ECB`, `CBC` o `CFB` (no distingue mayúsculas) |
| `imagen` | sí | Archivo en Base64. También acepta `data:image/png;base64,...` |
| `nombre` | no | Nombre del archivo (se usa para distinguir `.jpg` de `.jpeg`) |

Respuesta `200`:

```json
{
  "id_cifrada": 1,
  "id_imagen": 1,
  "algoritmo": "AES",
  "modo": "CBC",
  "iv": "3q2+7wAAAAAAAAAAAAAAAA==",
  "imagen_original": {
    "nombre": "gato.png", "formato": "png", "ancho": 320, "alto": 200,
    "tamano_bytes": 2656, "total_pixeles": 64000, "bytes_rgb": 192000,
    "muestra_rgb": [ { "x": 0, "y": 0, "r": 255, "g": 255, "b": 255 } ]
  },
  "tamano_cifrado": 192016,
  "datos_cifrados": "base64...",
  "imagen_cifrada": "base64 de un PNG..."
}
```

| Campo | Qué es |
|---|---|
| `id_cifrada` | El id que se usa para descifrar |
| `id_imagen` | La imagen original guardada en `imagenes` |
| `iv` | `null` en ECB; 16 bytes en Base64 en CBC y CFB (también queda guardado en la BD) |
| `tamano_cifrado` | ECB y CBC: `bytes_rgb` más el relleno. CFB: igual a `bytes_rgb` |
| `datos_cifrados` | Exportación de los bytes cifrados completos |
| `imagen_cifrada` | PNG para **ver** el cifrado (pestaña Visualize en Postman) |

### POST `/aes/descifrar`

Solo se envía el `id_cifrada`. La API busca el registro en `imagenes_cifradas` y descifra con el
**modo** y el **IV** con que se cifró, usando la llave fija. Si se manda `?modo=...` o una `llave`, se ignoran.

Es `POST` y no `GET` porque crea un registro: guarda la imagen recuperada en la BD.

```
POST http://localhost:3001/cripto/api/aes/descifrar
```

```json
{
  "id_cifrada": 1
}
```

Respuesta `200`:

```json
{
  "id_imagen": 2,
  "id_cifrada": 1,
  "algoritmo": "AES",
  "modo": "CBC",
  "nombre": "descifrada_gato.png",
  "formato": "png",
  "ancho": 320,
  "alto": 200,
  "tamano_bytes": 2642,
  "imagen": "iVBORw0KGgo..."
}
```

### Errores

Todos regresan `{"mensaje": "..."}`.

| Caso | Status |
|---|---|
| Cifrar sin `?modo=` o con un modo que no es ECB/CBC/CFB | 400 |
| Descifrar en otro algoritmo (p. ej. una imagen de DES en `/aes/descifrar`) | 400 |
| Base64 inválido, archivo que no es BMP/PNG/JPG/JPEG | 400 |
| Falta `id_cifrada` | 400 |
| Registro cifrado con otra llave o dañado (ECB y CBC) | 400 `No se pudo descifrar: los datos están dañados o se cifraron con otra llave` |
| Registro cifrado con otra llave (CFB) | 200 con una imagen de ruido (ver *Modos de operación*) |
| `id_cifrada` no existe | 404 |

### Probar con Postman

1. En Postman: **Import** y elige `postman/api_cripto.postman_collection.json`. Si ya la tenías,
   impórtala otra vez y reemplázala.
2. Ejecuta **AES / Cifrar (ECB)**, **Cifrar (CBC)** o **Cifrar (CFB)**. Traen una imagen pequeña de
   ejemplo y guardan el `id_cifrada` en las variables de la colección.
3. Ejecuta **AES / Descifrar** (solo manda `id_cifrada`). Descifra el último que cifraste.
4. En la respuesta abre la pestaña **Visualize** para ver la imagen cifrada o recuperada.

Para usar tu propia imagen, copia su Base64 al portapapeles y pégalo en el campo `"imagen"`
(o en la variable de colección `imagen_base64`):

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("C:\ruta\a\imagen.png")) | Set-Clipboard
```

Para guardar la imagen que regresa la API (`imagen` o `imagen_cifrada`), copia el Base64 al
portapapeles y ejecuta:

```powershell
[IO.File]::WriteAllBytes("C:\ruta\salida.png", [Convert]::FromBase64String((Get-Clipboard -Raw).Trim()))
```

### Agregar otro algoritmo (DES, Hill...)

1. Crear `functions/algorithms/DES.java` que implemente `Cifrador` (nombre, tamaño de bloque, modos,
   `cifrar()` y `descifrar()`), con su propia llave fija dentro de la clase.
2. Crear `routes/DESRoute.java` y `controllers/DESController.java` copiando los de AES y
   cambiando `new AES()` por `new DES()`.

Los pasos de imagen, IV, BD y validación de modo ya son comunes (`CifradoImagenFunctions`).

---

## Base de datos

- Imagen oficial `mysql:8.4` (versión LTS). En DataGrip/Workbench conéctate como **MySQL** a `localhost:3307`.
- Usuario `root`, password `root`, base de datos `cripto`.
- Los datos se guardan en el volumen `cripto_mysql_data`, así que sobreviven a `docker compose down`.
- `max_allowed_packet = 256M` e `innodb_redo_log_capacity = 1G` para poder guardar imágenes grandes en `LONGBLOB`
  (MySQL solo acepta BLOBs de hasta el 10% del redo log por transacción, unos 100 MB).

### Tablas

| Tabla | Para qué |
|---|---|
| `imagenes` | Imágenes **sin cifrar**: la original que se sube (`origen='ORIGINAL'`) y la recuperada al descifrar (`origen='DESCIFRADA'`). Guarda nombre, formato, ancho, alto, tamaño en bytes y el archivo. |
| `imagenes_cifradas` | Bytes **cifrados** más lo necesario para descifrar: algoritmo, modo, IV, formato original y dimensiones. La **llave no se guarda** (es fija, está en el código). |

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
Get-Content db\init\02_nueva_tabla.sql | docker compose exec -T db mysql -uroot -proot cripto
```

(En Git Bash, Linux o macOS: `docker compose exec -T db mysql -uroot -proot cripto < db/init/02_nueva_tabla.sql`.)

Usa `CREATE TABLE IF NOT EXISTS` para que el script se pueda ejecutar más de una vez sin error.

---

## Notas

- Se usa **Tomcat 9** porque el código base usa `javax.ws.rs` (Jersey 2). Tomcat 10+ requiere `jakarta.*`.
- Las imágenes (`byte[]`) viajan en JSON como **Base64**, igual que la foto en el código base del profesor.
- CORS está abierto (`*`) porque todo corre en local.
