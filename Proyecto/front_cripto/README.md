# Front: cifrado de imágenes

Interfaz web para la API `api_cripto` (Hill, DES, AES y RSA con ECB, CBC y CFB).
Es HTML + CSS + JavaScript puro: **no hay que instalar nada ni compilar**.

## Correr

1. Levanta el backend (ver `../COMO_CORRER.md` o `../api_cripto/README.md`).
2. Doble clic en `index.html`. Arriba a la derecha debe decir **"API y BD ok"**.

Si la API está en otra URL, cámbiala en el campo **API** de la barra superior y presiona **Conectar**
(se guarda en `localStorage`). La URL por defecto es `http://localhost:8080/cripto/api`.

Para servirlo por HTTP en lugar de abrir el archivo: `python -m http.server 5500` o `npx serve -l 5500`
dentro de esta carpeta.

## Estructura

```
front_cripto/
├── index.html        las 5 pestañas (cifrar, comparar, llaves, historial, píxeles)
├── css/estilos.css
└── js/
    ├── api.js        cliente de la API: una función por endpoint, errores {"mensaje"} -> Error
    ├── metricas.js   entropía, correlación de píxeles vecinos y % de bloques repetidos (en el navegador)
    └── app.js        lógica de la interfaz
```

Los scripts son clásicos (no `type="module"`) a propósito: así funciona abriendo `index.html` directo
desde el disco (`file://`), donde Chrome bloquea los módulos ES.

## Endpoints que usa

| Pantalla | Endpoints |
|---|---|
| Barra superior | `GET /estado`, `GET /algoritmos` (llena los selectores) |
| 1. Cifrar y descifrar | `POST /imagenes`, `GET /imagenes`, `GET /imagenes/{id}`, `GET /llaves/generar`, `POST /llaves/validar`, `POST /cifradas`, `GET /cifradas/{id}/vista`, `POST /cifradas/{id}/descifrar` |
| 2. Comparar modos | `GET /llaves/generar`, `POST /cifradas` (una vez por modo), `GET /cifradas/{id}/vista` |
| 3. Llaves | `GET /llaves/generar`, `POST /llaves/validar` |
| 4. Historial | `GET /cifradas`, `GET /imagenes`, `GET /cifradas/{id}/exportar`, `GET /cifradas/{id}/datos`, `POST /cifradas/importar`, `DELETE /cifradas/{id}`, `DELETE /imagenes/{id}` |
| 5. Píxeles RGB | `GET /imagenes/{id}/rgb`, `GET /imagenes/{id}/rgb.csv`, `GET /imagenes/{id}/comparar/{otra}` |

## Métricas de "Comparar modos"

Se calculan en el navegador leyendo la imagen cifrada (`/cifradas/{id}/vista`) en un `<canvas>`:

- **Entropía** de los bytes RGB: 8 es el máximo (bytes uniformes). Una buena cifra se acerca a 8.
- **Correlación** horizontal, vertical y diagonal de la luminancia de píxeles vecinos (20 000 pares).
  En una foto es cercana a 1; en una buena cifra, cercana a 0.
- **Bloques repetidos**: % de bloques del tamaño del algoritmo (AES 16 B, DES 8 B, Hill n B) que ya habían
  aparecido. ECB conserva las repeticiones del original; CBC y CFB no.
