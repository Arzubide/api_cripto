# API Cripto: cifrado de imágenes

API REST en **Java 21** (JAX-RS / Jersey 2 sobre **Tomcat 9**) que cifra y descifra imágenes con
**Hill, DES, AES y RSA** y los modos de operación **ECB, CBC y CFB**.
Las imágenes se guardan en **MariaDB sobre Alpine**.

El frontend está en la carpeta hermana `../front_cripto` (HTML + JS, se abre con doble clic en `index.html`)
y consume esta API en `http://localhost:8080/cripto/api`.
La referencia completa de los endpoints está en [API para el frontend](#api-para-el-frontend).

> **Guía paso a paso para correr todo (BD + API + front), con o sin Docker:** `../COMO_CORRER.md`.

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
| `GET http://localhost:8080/cripto/api/hola` | `{"mensaje":"hola cripto"}` |
| `GET http://localhost:8080/cripto/api/estado` | `{"api":"ok","java":"21...","base_datos":"ok","tablas":["imagenes","imagenes_cifradas"]}` |

```powershell
curl.exe http://localhost:8080/cripto/api/hola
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
| API (Tomcat) | `cripto_api:8080` | `localhost:8080` |
| MariaDB | `cripto_db:3306` | `localhost:3307` (usuario `root`, password `root`, BD `cripto`) |

Si el puerto ya está ocupado en tu máquina, crea un archivo `.env` junto a `docker-compose.yml`:

```env
API_PORT=8081
DB_PORT=3308
```

Puedes conectarte con DBeaver, MySQL Workbench, etc. a `localhost:3307` con root/root.

---

### Sin Docker (Tomcat 9 y MariaDB instalados)

Resumen (detalle en `../COMO_CORRER.md`, opción B):

1. En MariaDB ejecuta `tomcat-local/crear_bd.sql`, `db/init/01_esquema.sql` y `db/init/02_cifrado.sql`.
2. `mvn clean package -DskipTests` (requiere JDK 21).
3. Copia `target/tomcat-lib/*.jar` a `<tomcat>/lib/`, `tomcat-local/cripto.xml` a `<tomcat>/conf/Catalina/localhost/`
   (apunta a `localhost:3306`; edita usuario/contraseña ahí) y `target/cripto.war` a `<tomcat>/webapps/`.
4. `<tomcat>/bin/startup.bat` y prueba `http://localhost:8080/cripto/api/estado`.

`tomcat-local/cripto.xml` tiene prioridad sobre el `META-INF/context.xml` del war (que apunta a `db:3306`,
el contenedor de Docker), así que no hay que cambiar código para correr fuera de Docker.

---

## Estructura

```
api_cripto/
├── docker-compose.yml          # servicios: db (MariaDB Alpine) + api (Tomcat 9 + Java 21)
├── Dockerfile                  # compila el .war con Maven y lo despliega en Tomcat
├── pom.xml                     # dependencias (Jersey, Jackson, multipart, driver MariaDB)
├── tomcat-local/               # solo para correr SIN Docker: cripto.xml (BD en localhost) y crear_bd.sql
├── db/
│   └── init/
│       ├── 01_esquema.sql      # tablas: imagenes, imagenes_cifradas
│       └── 02_cifrado.sql      # columnas extra de imagenes_cifradas (contenido, sha256, ...)
└── src/main/
    ├── webapp/
    │   ├── WEB-INF/web.xml     # Jersey en /api/* (+ JSON y multipart)
    │   └── META-INF/context.xml# pool de conexiones a la BD (root/root @ db:3306/cripto)
    └── java/cripto/
        ├── routes/             # URL + método HTTP + parámetros. Sin lógica.
        │   ├── HolaRoute.java, EstadoRoute.java
        │   ├── AlgoritmosRoute.java   # /algoritmos
        │   ├── ImagenesRoute.java     # /imagenes
        │   ├── LlavesRoute.java       # /llaves
        │   └── CifradasRoute.java     # /cifradas (cifrar, descifrar, exportar)
        ├── controllers/        # valida la entrada, llama a functions y arma la Response
        │   ├── AlgoritmosController.java, ImagenesController.java
        │   ├── LlavesController.java, CifradasController.java
        │   └── HolaController.java, EstadoController.java
        ├── functions/          # lógica pura: algoritmos, modos, imágenes, consultas SQL
        │   ├── cifrado/                # MOTOR CRIPTOGRÁFICO (sin HTTP ni BD)
        │   │   ├── CifradorBloque.java # interfaz: cifrar/descifrar UN bloque
        │   │   ├── Hill.java           # Hill n×n mod 256 (inversa por Gauss-Jordan, det por Bareiss)
        │   │   ├── BloqueJce.java      # AES / DES: solo la función de un bloque (javax.crypto ECB/NoPadding)
        │   │   ├── ModosOperacion.java # ECB, CBC y CFB implementados a mano + relleno PKCS#7
        │   │   ├── Rsa.java            # RSA con BigInteger: generación, m^e mod n, TCR
        │   │   └── Algoritmo.java, Modo.java
        │   ├── LlaveFunctions.java     # generar / leer / validar llaves
        │   ├── CodecImagen.java        # leer BMP/PNG/JPG, imagen <-> bytes RGB
        │   ├── ImagenFunctions.java    # subir, metadatos, RGB, comparar
        │   ├── CifradoFunctions.java   # flujo cifrar -> BD -> descifrar -> SHA-256
        │   ├── HashFunctions.java      # SHA-256
        │   ├── ImagenesBD.java, CifradasBD.java   # SQL
        │   └── AlgoritmosFunctions.java, Hex.java
        └── shared/             # código común a todos los módulos (DRY)
            ├── BaseDatos.java        # BaseDatos.conexion() -> Connection del pool
            ├── Respuesta.java        # {"mensaje": "..."}
            ├── Respuestas.java       # Respuestas.ok(obj), .mensaje(txt), .error(status, txt), .archivo(...)
            ├── JsonConfig.java       # ObjectMapper compartido (fechas, byte[] en Base64)
            ├── ManejadorErrores.java # excepción -> JSON (IllegalArgument = 400, NoSuchElement = 404)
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
`ManejadorErrores` lo convierte en `400 {"mensaje":"..."}`. Si algo no existe,
`throw new NoSuchElementException("mensaje")` se convierte en `404`.

### Rutas base

```
http://localhost:8080 / cripto / api / hola
                        │        │     └─ @Path de la route
                        │        └─ <url-pattern> en WEB-INF/web.xml
                        └─ nombre del .war (<finalName> en pom.xml)
```

---

## API para el frontend

Base: `http://localhost:8080/cripto/api`. Todas las respuestas son JSON salvo las que regresan imágenes o archivos.
Los errores siempre vienen como `{"mensaje": "..."}` con código `400` (datos inválidos, llave incorrecta),
`404` (no existe) o `500`. CORS está abierto, así que el front puede correr en cualquier puerto (Vite, Angular CLI, etc.).

Las URLs que vienen dentro de las respuestas (`urls.vista`, `urls.archivo`, ...) son **relativas a la base**:
`<img src={BASE + "/" + r.urls.vista}>`.

### Flujo típico

```
1. POST /imagenes                  (multipart, campo "archivo")      -> idImagen + metadatos
2. GET  /llaves/generar?algoritmo=AES&tamano=128                     -> llave (+ iv sugerido)
3. POST /cifradas                  {idImagen, algoritmo, modo, llave} -> idCifrada, iv, urls.vista
4. GET  /cifradas/{idCifrada}/vista                                  -> PNG con la imagen cifrada
5. POST /cifradas/{idCifrada}/descifrar  {llave}                     -> idImagenRecuperada + SHA-256
6. GET  /imagenes/{idImagenRecuperada}/archivo                       -> imagen recuperada
```

Si quieren hacerlo en **una sola petición** (subir y recibir la imagen cifrada), usen `POST /cifradas/directo`.

### Algoritmos, modos y llaves

| Algoritmo | Modos | Tamaño (`tamano` en `/llaves/generar`) | Formato de la llave |
|---|---|---|---|
| `HILL` | ECB, CBC, CFB | n de la matriz n×n, 2 a 8 (default 3: 1 bloque = 1 píxel) | `"3 2 7; 1 5 9; 4 6 11"` o `"[[3,2,7],[1,5,9],[4,6,11]]"`, valores 0-255, determinante **impar** |
| `DES` | ECB, CBC, CFB | 64 bits (56 efectivos) | 16 dígitos hex |
| `AES` | ECB, CBC, CFB | 128, 192 o 256 bits (default 128) | 32, 48 o 64 dígitos hex |
| `RSA` | (no usa modos) | 512 a 4096 bits (default 1024) | pública `pub:<n>:<e>` para cifrar, privada `priv:<n>:<d>:<p>:<q>` para descifrar (hex) |

- **IV**: para CBC y CFB es opcional al cifrar. Si no lo mandan, el servidor genera uno aleatorio, lo guarda y lo regresa
  en `iv`. Mide lo mismo que el bloque: AES 16 bytes, DES 8, Hill n.
- **Contenido** (`contenido`, opcional):
  - `PIXELES` (default): se cifran los bytes R,G,B de cada píxel. La imagen cifrada se puede ver y se nota la
    diferencia entre modos (con ECB se sigue viendo la silueta). Se valida comparando el SHA-256 de los píxeles.
  - `ARCHIVO`: se cifra el archivo completo. La imagen recuperada es **idéntica byte por byte**, así que el SHA-256
    del archivo original y el del recuperado coinciden.

### Endpoints

#### Catálogo

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/algoritmos` | Algoritmos, modos, tamaños de llave y formatos, para llenar los `<select>` del front. |
| GET | `/estado` | Salud de la API y la BD. |

#### Imágenes (carga de archivos)

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/imagenes` | Sube una imagen BMP/PNG/JPG/JPEG (máx. 30 MB, 25 MP). `multipart/form-data` con el campo **`archivo`**. Responde `201` con los metadatos. |
| GET | `/imagenes?origen=ORIGINAL\|DESCIFRADA` | Lista imágenes (sin los bytes). |
| GET | `/imagenes/{id}` | Metadatos: `ancho`, `alto`, `tamanoBytes`, `formato`, `totalPixeles`, `bytesRgb`, `sha256Archivo`, `sha256Pixeles`, `promedioRgb`. |
| GET | `/imagenes/{id}/archivo` | La imagen. `?descargar=true` para que el navegador la baje. |
| GET | `/imagenes/{id}/rgb?x=0&y=0&ancho=16&alto=16` | Componentes RGB: `pixeles[fila][columna] = [R,G,B]`. Máximo 65 536 píxeles por petición. |
| GET | `/imagenes/{id}/rgb.csv` | Todos los píxeles en CSV (`x,y,r,g,b`). |
| GET | `/imagenes/{id}/comparar/{otra}` | SHA-256 de ambas imágenes (archivo y píxeles) y cuántos bytes RGB difieren. |
| DELETE | `/imagenes/{id}` | Borra la imagen. |

#### Llaves

| Método | Ruta | Qué hace |
|---|---|---|
| GET | `/llaves/generar?algoritmo=HILL&tamano=3` | Genera una llave aleatoria segura. Hill además regresa `matriz`, `inversa` y `determinanteMod256`; RSA regresa `llavePublica`, `llavePrivada`, `n`, `e`, `d`, `p`, `q`. Los cifradores de bloque incluyen un `iv` sugerido. |
| POST | `/llaves/validar` | `{"algoritmo":"DES","llave":"..."}` responde `{"valida":true/false,"mensaje":"...","advertencias":[...]}` y propiedades de la llave. Para RSA pueden mandar `llavePublica` y `llavePrivada` y responde `sonPareja`. |

Validaciones que se hacen: longitud de AES/DES, llaves débiles y semidébiles de DES (y aviso de paridad),
matriz de Hill cuadrada con determinante impar (invertible mod 256), RSA con `p·q = n`, `p` y `q` primos y `d` invertible mod φ(n).

#### Cifrado y descifrado

| Método | Ruta | Qué hace |
|---|---|---|
| POST | `/cifradas` | Cifra una imagen ya subida. Cuerpo abajo. `?incluirVista=true` agrega `vistaBase64` (PNG como data URL). Responde `201`. |
| POST | `/cifradas/directo` | Sube y cifra en una sola petición. `multipart/form-data` con `archivo`, `algoritmo`, `modo`, `llave` y opcionales `iv`, `contenido`. Por default incluye `vistaBase64`. |
| GET | `/cifradas?idImagen=1` | Lista las imágenes cifradas. |
| GET | `/cifradas/{id}` | Metadatos (algoritmo, modo, iv, tamaños, sha256 del texto plano). |
| GET | `/cifradas/{id}/vista` | Los bytes cifrados dibujados como PNG (para mostrar la imagen cifrada). |
| GET | `/cifradas/{id}/datos` | **Exportar** los bytes cifrados crudos (`.bin`). |
| GET | `/cifradas/{id}/exportar` | **Exportar** un `.json` con los datos cifrados (Base64) y todo lo necesario para descifrar, menos la llave. |
| POST | `/cifradas/importar` | Sube ese `.json` (como cuerpo JSON) y crea una imagen cifrada nueva para descifrarla. |
| POST | `/cifradas/{id}/descifrar` | Descifra, **guarda la imagen recuperada** y compara SHA-256. Cuerpo: `{"llave":"...","iv":"opcional"}`. |
| DELETE | `/cifradas/{id}` | Borra la imagen cifrada. |

Cuerpo de `POST /cifradas`:

```json
{
  "idImagen": 1,
  "algoritmo": "AES",
  "modo": "CBC",
  "llave": "00112233445566778899aabbccddeeff",
  "iv": "opcional, hex",
  "contenido": "PIXELES"
}
```

Respuesta (resumida):

```json
{
  "idCifrada": 7, "idImagen": 1, "algoritmo": "AES", "modo": "CBC",
  "iv": "9f3c...", "contenido": "PIXELES", "parametros": "bits=128",
  "ancho": 256, "alto": 256, "tamanoPlano": 196608, "tamanoCifrado": 196624,
  "tiempoMs": 3, "sha256Plano": "c61d...", "sha256Cifrado": "5a0e...",
  "urls": { "vista": "cifradas/7/vista", "datos": "cifradas/7/datos",
            "exportar": "cifradas/7/exportar", "descifrar": "cifradas/7/descifrar" }
}
```

Respuesta de `POST /cifradas/{id}/descifrar`:

```json
{
  "idCifrada": 7, "idImagenRecuperada": 12, "nombre": "recuperada_foto.png",
  "formato": "png", "ancho": 256, "alto": 256, "tamanoBytes": 8965, "tiempoMs": 2,
  "validacion": {
    "algoritmoHash": "SHA-256",
    "sobre": "bytes RGB de la imagen",
    "sha256Original": "c61d...",
    "sha256Recuperada": "c61d...",
    "coinciden": true,
    "sha256ArchivoOriginal": "f4bd...",
    "sha256ArchivoRecuperado": "83d2...",
    "archivosIdenticos": false
  },
  "urls": { "archivo": "imagenes/12/archivo", "descargar": "imagenes/12/archivo?descargar=true" }
}
```

`validacion.coinciden` es la prueba que pide el profe: el SHA-256 de la original y el de la recuperada son iguales.
Con `contenido=PIXELES` el archivo recuperado se vuelve a codificar (un JPG se guarda como PNG para no perder calidad),
por eso `archivosIdenticos` puede ser `false` aunque los píxeles sean idénticos. Con `contenido=ARCHIVO` también es `true`.

Con una llave o IV incorrectos: en ECB y CBC casi siempre responde `400` ("Relleno PKCS#7 inválido");
en CFB no hay relleno, así que sí "descifra" pero sale ruido y `coinciden` es `false`.

### Ejemplos con curl (PowerShell)

```powershell
curl.exe -F "archivo=@C:\ruta\foto.png" http://localhost:8080/cripto/api/imagenes
curl.exe "http://localhost:8080/cripto/api/llaves/generar?algoritmo=AES&tamano=128"
curl.exe -H "Content-Type: application/json" -d '{\"idImagen\":1,\"algoritmo\":\"AES\",\"modo\":\"ECB\",\"llave\":\"00112233445566778899aabbccddeeff\"}' http://localhost:8080/cripto/api/cifradas
curl.exe -o cifrada.png http://localhost:8080/cripto/api/cifradas/1/vista
curl.exe -H "Content-Type: application/json" -d '{\"llave\":\"00112233445566778899aabbccddeeff\"}' http://localhost:8080/cripto/api/cifradas/1/descifrar
```

### Ejemplo en el front (fetch)

```js
const BASE = "http://localhost:8080/cripto/api";

// 1) subir
const fd = new FormData();
fd.append("archivo", inputFile.files[0]);
const imagen = await (await fetch(`${BASE}/imagenes`, { method: "POST", body: fd })).json();

// 2) llave
const { llave } = await (await fetch(`${BASE}/llaves/generar?algoritmo=AES&tamano=128`)).json();

// 3) cifrar
const cif = await (await fetch(`${BASE}/cifradas`, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ idImagen: imagen.idImagen, algoritmo: "AES", modo: "CBC", llave }),
})).json();
imgCifrada.src = `${BASE}/${cif.urls.vista}`;

// 4) descifrar
const rec = await (await fetch(`${BASE}/${cif.urls.descifrar}`, {
  method: "POST",
  headers: { "Content-Type": "application/json" },
  body: JSON.stringify({ llave }),
})).json();
imgRecuperada.src = `${BASE}/${rec.urls.archivo}`;
console.log("SHA-256 coinciden:", rec.validacion.coinciden);
```

### Notas del motor criptográfico

- **Modos implementados a mano** en `ModosOperacion`: AES y DES solo usan de Java la función de cifrar **un bloque**
  (`ECB/NoPadding`); el encadenamiento de CBC y CFB y el relleno PKCS#7 los hace nuestro código. Se comprobó que
  el resultado de CBC y CFB es idéntico al de `AES/CBC/PKCS5Padding` y `AES/CFB/NoPadding` de Java.
- **Hill** trabaja módulo 256 (bytes). La matriz es invertible solo si su determinante es impar.
  Con n = 3 cada bloque es un píxel (R, G, B).
- **RSA** está hecho con `BigInteger`: `c = m^e mod n`, `m = c^d mod n` (con Teorema Chino del Residuo si la llave
  privada incluye `p` y `q`). Los bytes se parten en bloques de `k-1` bytes (`k` = bytes de `n`) para que `m < n`;
  cada bloque cifrado mide `k` bytes, así que el cifrado crece un poco. Es RSA "de libro" (sin OAEP): es determinista,
  igual que ECB, y en la práctica RSA no se usa para cifrar datos grandes sino para cifrar una llave simétrica.
  Con llaves de 2048 bits descifrar una foto de 6 MP tarda unos 17 s; con 1024 bits es mucho más rápido.
- Las imágenes con transparencia (PNG con canal alfa) se procesan solo en RGB, como pide el proyecto.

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
| `imagenes_cifradas` | Bytes **cifrados** más lo necesario para descifrar: algoritmo, modo, IV, contenido (PIXELES/ARCHIVO), formato original, dimensiones y el SHA-256 del texto plano para validar. La **llave no se guarda**. |

> **Si ya tenías la BD levantada antes de este cambio**, agrega las columnas nuevas con la Opción B de abajo usando
> `db/init/02_cifrado.sql`, o recrea la BD con `docker compose down -v` (borra los datos).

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
- Las imágenes se suben como `multipart/form-data` y se descargan como binario. Los `byte[]` que van dentro de JSON (exportar/importar) viajan como **Base64**.
- CORS está abierto (`*`) porque todo corre en local.
