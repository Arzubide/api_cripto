/*
  api.js
  Cliente de la API REST api_cripto. Todas las llamadas al backend pasan por aquí.
  La URL base se guarda en localStorage para poder cambiarla desde la barra superior
  (por ejemplo si Tomcat corre en otro puerto).
*/

const API_DEFAULT = "http://localhost:8080/cripto/api";

const Api = {
  base() {
    return (localStorage.getItem("apiBase") || API_DEFAULT).replace(/\/+$/, "");
  },

  setBase(url) {
    localStorage.setItem("apiBase", url.trim().replace(/\/+$/, ""));
  },

  /** Convierte una URL relativa de la API ("cifradas/7/vista") en absoluta. */
  url(relativa) {
    return this.base() + "/" + String(relativa).replace(/^\/+/, "");
  },

  /** Petición genérica. Lanza Error con el "mensaje" que manda el backend cuando falla. */
  async peticion(metodo, ruta, cuerpo) {
    const opciones = { method: metodo, headers: {} };
    if (cuerpo instanceof FormData) {
      opciones.body = cuerpo;                       // el navegador pone el boundary del multipart
    } else if (cuerpo !== undefined) {
      opciones.headers["Content-Type"] = "application/json";
      opciones.body = JSON.stringify(cuerpo);
    }

    let resp;
    try {
      resp = await fetch(this.url(ruta), opciones);
    } catch (e) {
      throw new Error("No se pudo conectar con la API en " + this.base() + ". ¿Está corriendo Tomcat?");
    }

    const texto = await resp.text();
    let datos = null;
    try { datos = texto ? JSON.parse(texto) : null; } catch { datos = texto; }

    if (!resp.ok) {
      const msg = datos && datos.mensaje ? datos.mensaje : `Error ${resp.status} en ${metodo} /${ruta}`;
      throw new Error(msg);
    }
    return datos;
  },

  get(ruta) { return this.peticion("GET", ruta); },
  post(ruta, cuerpo) { return this.peticion("POST", ruta, cuerpo); },
  borrar(ruta) { return this.peticion("DELETE", ruta); },

  // ------------------------------------------------------------ endpoints
  estado() { return this.get("estado"); },
  algoritmos() { return this.get("algoritmos"); },

  subirImagen(archivo) {
    const fd = new FormData();
    fd.append("archivo", archivo);
    return this.post("imagenes", fd);
  },
  imagenes(origen) { return this.get("imagenes" + (origen ? "?origen=" + origen : "")); },
  imagen(id) { return this.get("imagenes/" + id); },
  rgb(id, x, y, ancho, alto) { return this.get(`imagenes/${id}/rgb?x=${x}&y=${y}&ancho=${ancho}&alto=${alto}`); },
  compararImagenes(a, b) { return this.get(`imagenes/${a}/comparar/${b}`); },
  borrarImagen(id) { return this.borrar("imagenes/" + id); },

  generarLlave(algoritmo, tamano) {
    return this.get(`llaves/generar?algoritmo=${encodeURIComponent(algoritmo)}` + (tamano ? `&tamano=${tamano}` : ""));
  },
  validarLlave(cuerpo) { return this.post("llaves/validar", cuerpo); },

  cifrar(cuerpo) { return this.post("cifradas", cuerpo); },
  cifradas(idImagen) { return this.get("cifradas" + (idImagen ? "?idImagen=" + idImagen : "")); },
  descifrar(idCifrada, llave, iv) {
    const cuerpo = { llave };
    if (iv) cuerpo.iv = iv;
    return this.post(`cifradas/${idCifrada}/descifrar`, cuerpo);
  },
  importar(json) { return this.post("cifradas/importar", json); },
  borrarCifrada(id) { return this.borrar("cifradas/" + id); },
};
