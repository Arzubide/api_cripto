# Cómo correr todo el proyecto (Windows)

El proyecto tiene dos partes, cada una en su carpeta:

```
Proyecto/
├── api_cripto/     backend: API REST Java 21 (Jersey) en Tomcat 9 + base de datos MariaDB
└── front_cripto/   frontend: página web (HTML + CSS + JavaScript, sin instalar nada)
```

El front habla con la API en `http://localhost:8080/cripto/api`. Primero se levanta el backend y luego se abre el front.

Hay dos formas de levantar el backend. **Usa la A** si puedes instalar Docker Desktop: es un solo comando y no
necesitas Java, Maven, Tomcat ni MariaDB en tu PC. La B es para correrlo con tu Tomcat y tu MariaDB instalados.

---

## Opción A (recomendada): con Docker Desktop

### Requisitos

- [Docker Desktop](https://www.docker.com/products/docker-desktop/) instalado y **abierto** (la ballena en la barra de tareas debe decir "running").

### Pasos

1. Abre **PowerShell** en la carpeta del backend:

   ```powershell
   cd "C:\Users\raull\OneDrive\Escritorio\ESCOM\Sexto semestre\Criptografia\Proyecto\api_cripto"
   ```

2. Levanta la base de datos y la API (la primera vez tarda unos minutos porque descarga imágenes y dependencias de Maven):

   ```powershell
   docker compose up -d --build
   ```

   Esto hace todo solo: crea MariaDB, ejecuta los scripts `db/init/01_esquema.sql` y `db/init/02_cifrado.sql`,
   compila el `.war` con Maven y lo despliega en Tomcat 9.

3. Comprueba que funciona (espera unos 20 segundos a que Tomcat arranque):

   ```powershell
   curl.exe http://localhost:8080/cripto/api/estado
   ```

   Debe responder `{"api":"ok", ... "base_datos":"ok","tablas":["imagenes","imagenes_cifradas"]}`.

4. **Solo si ya habías levantado la BD antes** de que existiera `02_cifrado.sql` (si al cifrar sale un error de
   columna `contenido` desconocida), agrega las columnas nuevas sin perder datos:

   ```powershell
   Get-Content db\init\02_cifrado.sql | docker compose exec -T db mariadb -uroot -proot cripto
   ```

   (O borra la BD y créala de nuevo: `docker compose down -v` y luego `docker compose up -d --build`.)

5. Abre el front: ve a la carpeta `front_cripto` y haz **doble clic en `index.html`**. Listo.

### Comandos útiles

| Qué | Comando (en `api_cripto`) |
|---|---|
| Ver logs de la API | `docker compose logs -f api` |
| Recompilar después de cambiar código Java | `docker compose up -d --build api` |
| Apagar (conserva los datos) | `docker compose down` |
| Apagar y borrar la base de datos | `docker compose down -v` |
| Consola SQL | `docker compose exec db mariadb -uroot -proot cripto` |

La BD también queda accesible desde tu PC en `localhost:3307` (root / root) para DBeaver, HeidiSQL o Workbench.

---

## Opción B: sin Docker (Tomcat 9 + MariaDB instalados en Windows)

### Requisitos

| Qué | Versión | Notas |
|---|---|---|
| JDK | **21** | `java -version` debe decir 21. Configura `JAVA_HOME` apuntando al JDK 21. |
| Maven | 3.9+ | `mvn -v` (o usa el Maven que trae IntelliJ / NetBeans). |
| Tomcat | **9.0.x** | No sirve Tomcat 10/11: el código usa `javax.ws.rs`. Ya tienes `C:\Users\raull\apache-tomcat-9.0.109`. |
| MariaDB | 10.6+ u 11 | El instalador de Windows trae **HeidiSQL**. Usuario `root`, recuerda la contraseña que pongas. |

### 1. Base de datos

Con **HeidiSQL** (lo más fácil): conéctate a `localhost:3306` con root, abre una pestaña de consulta y ejecuta,
en este orden, el contenido de:

1. `api_cripto\tomcat-local\crear_bd.sql` (crea la BD `cripto`)
2. `api_cripto\db\init\01_esquema.sql` (tablas; selecciona antes la BD `cripto`)
3. `api_cripto\db\init\02_cifrado.sql` (columnas del módulo de cifrado)

O desde PowerShell, en la carpeta `api_cripto` (cambia la ruta de MariaDB y la contraseña si son distintas):

```powershell
$maria = "C:\Program Files\MariaDB 11.4\bin\mariadb.exe"
Get-Content tomcat-local\crear_bd.sql | & $maria -uroot -proot
Get-Content db\init\01_esquema.sql   | & $maria -uroot -proot cripto
Get-Content db\init\02_cifrado.sql   | & $maria -uroot -proot cripto
```

Para que las imágenes grandes siempre quepan, agrega en `my.ini` de MariaDB (sección `[mysqld]`)
`max_allowed_packet=256M` y reinicia el servicio de MariaDB.

### 2. Compilar el backend

```powershell
cd "C:\Users\raull\OneDrive\Escritorio\ESCOM\Sexto semestre\Criptografia\Proyecto\api_cripto"
mvn clean package -DskipTests
```

Genera `target\cripto.war` y el driver `target\tomcat-lib\mariadb-java-client-3.5.1.jar`.

### 3. Desplegar en Tomcat

Con `$tomcat = "C:\Users\raull\apache-tomcat-9.0.109"`:

```powershell
$tomcat = "C:\Users\raull\apache-tomcat-9.0.109"
# a) driver JDBC en la carpeta lib de Tomcat (lo usa el pool de conexiones)
Copy-Item target\tomcat-lib\*.jar "$tomcat\lib\"
# b) conexión a TU MariaDB (localhost:3306). Edita usuario/contraseña dentro del archivo si no son root/root
New-Item -ItemType Directory -Force "$tomcat\conf\Catalina\localhost" | Out-Null
Copy-Item tomcat-local\cripto.xml "$tomcat\conf\Catalina\localhost\cripto.xml"
# c) la aplicación
Copy-Item target\cripto.war "$tomcat\webapps\cripto.war"
# d) arrancar Tomcat (se abre una ventana con el log; ciérrala o usa shutdown.bat para apagar)
& "$tomcat\bin\startup.bat"
```

¿Por qué `cripto.xml`? El `.war` trae `META-INF/context.xml` apuntando a `db:3306`, que es el nombre del
contenedor de Docker. Tomcat da prioridad a `conf\Catalina\localhost\cripto.xml`, así que ahí se pone `localhost:3306`
sin tocar el código.

Prueba: `curl.exe http://localhost:8080/cripto/api/estado` debe decir `"base_datos":"ok"`.
Si cambias código Java: repite el paso 2 y vuelve a copiar `cripto.war` a `webapps` (Tomcat lo recarga solo).

Si el puerto 8080 está ocupado, cámbialo en `$tomcat\conf\server.xml` y pon la nueva URL en la barra superior del front.

---

## El front

No hay que instalar nada. Con el backend arriba:

- **Doble clic en `front_cripto\index.html`** (se abre en Chrome/Edge). Arriba a la derecha debe salir **"API y BD ok"** en verde.
- Si tu API está en otra URL o puerto, cámbiala en el campo **API** de arriba y presiona **Conectar** (se guarda en el navegador).

Opcional, servirlo con un servidor local (por ejemplo para que lo vea alguien más en tu red):

```powershell
cd ..\front_cripto
python -m http.server 5500      # luego abre http://localhost:5500
# o con Node:  npx serve -l 5500
```

### Qué hace cada pestaña

| Pestaña | Para qué |
|---|---|
| 1. Cifrar y descifrar | Subir imagen (BMP/PNG/JPG), elegir algoritmo, tamaño, modo y qué se cifra; generar o validar la llave; cifrar; ver original / cifrada / recuperada; descifrar y ver si los **SHA-256 coinciden**. Descargar la cifrada como PNG, `.bin` o `.json`. |
| 2. Comparar modos | Cifra la misma imagen con ECB, CBC y CFB y muestra las tres lado a lado con tiempo, tamaño, entropía, correlación de píxeles vecinos y % de bloques repetidos. |
| 3. Llaves | Generar llaves (Hill muestra la matriz, su inversa y el determinante; RSA la pública y la privada) y validar llaves (DES débiles, Hill no invertible, pareja RSA). |
| 4. Historial | Todas las imágenes cifradas y recuperadas guardadas en la BD: descifrar, exportar, importar un `.json`, borrar. |
| 5. Píxeles RGB | Ver los valores R, G, B de una región, descargar el CSV y comparar el SHA-256 de dos imágenes. |

### Flujo para la demo

1. Pestaña 1: arrastra una imagen → Algoritmo **AES**, modo **ECB** → **Generar llave** → **Cifrar imagen**.
   Se ve la silueta en la cifrada.
2. Cambia a **CBC** → **Cifrar imagen**: ahora es ruido.
3. **Descifrar y validar SHA-256** → recuadro verde "los SHA-256 coinciden".
4. Cambia un carácter de la llave y vuelve a descifrar → error de relleno (ECB/CBC) o recuadro rojo (CFB).
5. Pestaña 2 con la misma imagen → tabla comparativa de los tres modos.
6. Para RSA: elige **RSA**, **Generar llave** (cifra con la pública y el descifrado se prellena con la privada).

---

## Problemas comunes

| Síntoma | Solución |
|---|---|
| El front dice "sin conexión" | El backend no está arriba o la URL de la API es otra. Revisa `curl.exe http://localhost:8080/cripto/api/estado`. |
| `"base_datos":"error..."` | Docker: espera a que `cripto_db` esté "healthy" (`docker compose ps`). Sin Docker: revisa usuario/contraseña en `conf\Catalina\localhost\cripto.xml` y que el servicio MariaDB esté iniciado. |
| Error "Unknown column 'contenido'" al cifrar | Falta ejecutar `db\init\02_cifrado.sql` (paso 4 de la opción A o paso 1 de la B). |
| 404 en `/cripto/api/...` (sin Docker) | Tomcat no desplegó el war: revisa `$tomcat\logs\catalina.*.log`. Suele ser JDK distinto de 21 o usar Tomcat 10. |
| `Packet for query is too large` | Sube `max_allowed_packet` (opción B, `my.ini`). |
| Puerto 8080 o 3307 ocupado (Docker) | Crea `api_cripto\.env` con `API_PORT=8081` y/o `DB_PORT=3308`, y en el front pon `http://localhost:8081/cripto/api`. |
