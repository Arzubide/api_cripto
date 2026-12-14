/*
  app.js
  Lógica de la interfaz: pestañas, formularios y cómo se muestran las respuestas de la API.
*/

// ------------------------------------------------------------------ utilidades
const $ = id => document.getElementById(id);
const esc = s => String(s ?? "").replace(/[&<>"']/g, c => ({ "&": "&amp;", "<": "&lt;", ">": "&gt;", '"': "&quot;", "'": "&#39;" }[c]));
const kb = n => n == null ? "-" : n < 1024 ? n + " B" : n < 1048576 ? (n / 1024).toFixed(1) + " KB" : (n / 1048576).toFixed(2) + " MB";
const fmt = (n, d = 4) => (n == null || Number.isNaN(n)) ? "-" : Number(n).toFixed(d);

function dl(pares) {
  return '<dl class="kv">' + pares.filter(p => p).map(([k, v]) => `<dt>${esc(k)}</dt><dd>${v}</dd>`).join("") + "</dl>";
}

let temporizadorAviso;
function aviso(texto, error = false) {
  const a = $("aviso");
  a.textContent = texto;
  a.className = "aviso" + (error ? " error" : "");
  clearTimeout(temporizadorAviso);
  temporizadorAviso = setTimeout(() => a.classList.add("oculto"), error ? 7000 : 3000);
}

/** Ejecuta una acción async deshabilitando el botón y mostrando el error si falla. */
async function conBoton(boton, accion) {
  const txt = boton.textContent;
  boton.disabled = true;
  boton.classList.add("cargando");
  try {
    return await accion();
  } catch (e) {
    console.error(e);
    aviso(e.message, true);
  } finally {
    boton.disabled = false;
    boton.classList.remove("cargando");
    boton.textContent = txt;
  }
}

function cargarImg(img, url) {
  return new Promise((ok, mal) => {
    img.crossOrigin = "anonymous";
    img.onload = () => ok(img);
    img.onerror = () => mal(new Error("No se pudo cargar la imagen " + url));
    img.src = url;
  });
}

function llenarSelect(sel, opciones, valor) {
  sel.innerHTML = opciones.map(o => {
    const [v, t] = Array.isArray(o) ? o : [o, o];
    return `<option value="${esc(v)}">${esc(t)}</option>`;
  }).join("");
  if (valor != null && opciones.some(o => String(Array.isArray(o) ? o[0] : o) === String(valor))) sel.value = valor;
}

// ------------------------------------------------------------------ estado
const estado = {
  catalogo: null,
  imagen: null,          // metadatos de la imagen original elegida
  cifrada: null,         // última respuesta de POST /cifradas (o la abierta desde el historial)
  rsaPrivada: null,      // llave privada RSA generada (para prellenar el descifrado)
  imagenes: [],
};

const algo = nombre => estado.catalogo?.algoritmos.find(a => a.algoritmo === nombre);

function tamanoBloque(nombreAlg, tamano) {
  if (nombreAlg === "AES") return 16;
  if (nombreAlg === "DES") return 8;
  if (nombreAlg === "HILL") return Number(tamano) || 3;
  return null;
}

// ------------------------------------------------------------------ pestañas
document.querySelectorAll(".pestanas button").forEach(b => b.addEventListener("click", () => {
  document.querySelectorAll(".pestanas button").forEach(x => x.classList.toggle("activa", x === b));
  document.querySelectorAll(".tab").forEach(t => t.classList.toggle("activa", t.id === "tab-" + b.dataset.tab));
  if (b.dataset.tab === "historial") cargarHistorial();
  if (b.dataset.tab === "pixeles") cargarListaImagenes();
}));

// ------------------------------------------------------------------ conexión
async function conectar() {
  const pill = $("estadoApi");
  pill.textContent = "probando...";
  pill.className = "pildora gris";
  try {
    const e = await Api.estado();
    const bdOk = e.base_datos === "ok";
    pill.textContent = bdOk ? "API y BD ok" : "API ok, BD con error";
    pill.className = "pildora " + (bdOk ? "verde" : "roja");
    pill.title = JSON.stringify(e);
    estado.catalogo = await Api.algoritmos();
    llenarCatalogo();
    await cargarListaImagenes();
  } catch (err) {
    pill.textContent = "sin conexión";
    pill.className = "pildora roja";
    pill.title = err.message;
    aviso(err.message, true);
  }
}

$("apiBase").value = Api.base();
$("btnConectar").addEventListener("click", () => { Api.setBase($("apiBase").value || API_DEFAULT); conectar(); });
$("apiBase").addEventListener("keydown", e => { if (e.key === "Enter") $("btnConectar").click(); });

function llenarCatalogo() {
  const c = estado.catalogo;
  const nombres = c.algoritmos.map(a => [a.algoritmo, `${a.algoritmo} (${a.tipo})`]);
  for (const id of ["algoritmo", "cmpAlgoritmo", "llAlgoritmo", "vlAlgoritmo"]) llenarSelect($(id), nombres, $(id).value || "AES");
  llenarSelect($("contenido"), c.contenidos.map(x => [x.contenido, x.contenido + " · " + x.descripcion]), "PIXELES");
  alCambiarAlgoritmo();
  llenarTamanos("cmpAlgoritmo", "cmpTamano");
  llenarTamanos("llAlgoritmo", "llTamano");
}

function llenarTamanos(selAlg, selTam) {
  const a = algo($(selAlg).value);
  if (!a) return;
  const unidad = a.unidadTamano === "n" ? n => `${n}×${n}` : n => `${n} bits`;
  llenarSelect($(selTam), a.tamanos.map(t => [t, unidad(t)]), a.tamanoDefault);
}

function alCambiarAlgoritmo() {
  const a = algo($("algoritmo").value);
  if (!a) return;
  llenarTamanos("algoritmo", "tamano");
  const modos = estado.catalogo.modos.filter(m => a.modos.includes(m.modo));
  if (modos.length) {
    llenarSelect($("modo"), modos.map(m => [m.modo, `${m.modo} · ${m.descripcion}`]), $("modo").value || "CBC");
    $("modo").disabled = false;
  } else {
    llenarSelect($("modo"), [["", "(RSA no usa modos de operación)"]]);
    $("modo").disabled = true;
  }
  $("iv").disabled = !modos.length;
  $("ayudaLlave").textContent = a.algoritmo === "RSA" ? "pública pub:n:e" : "";
  $("llave").placeholder = a.formatoLlave;
  $("llave").value = "";
  $("detalleLlave").innerHTML = "";
  estado.rsaPrivada = null;
  alCambiarModo();
}

function alCambiarModo() {
  const m = estado.catalogo?.modos.find(x => x.modo === $("modo").value);
  $("iv").disabled = !m || m.usaIv !== "true";
  if ($("iv").disabled) $("iv").value = "";
}

$("algoritmo").addEventListener("change", alCambiarAlgoritmo);
$("modo").addEventListener("change", alCambiarModo);
$("cmpAlgoritmo").addEventListener("change", () => llenarTamanos("cmpAlgoritmo", "cmpTamano"));
$("llAlgoritmo").addEventListener("change", () => llenarTamanos("llAlgoritmo", "llTamano"));

// ------------------------------------------------------------------ llaves (vista)
function matrizHtml(m) {
  return `<span class="matriz" style="grid-template-columns:repeat(${m.length},auto)">` +
    m.flat().map(v => `<span>${v}</span>`).join("") + "</span>";
}

function detalleLlaveHtml(r) {
  const pares = [["Algoritmo", esc(r.algoritmo)]];
  if (r.algoritmo === "HILL") {
    pares.push(["Matriz K", matrizHtml(r.matriz)], ["Inversa K⁻¹ mod 256", matrizHtml(r.inversa)], ["det(K) mod 256", r.determinanteMod256 + " (impar → invertible)"]);
  } else if (r.algoritmo === "RSA") {
    pares.push(["Bits", r.tamanoBits],
      ["Pública (cifrar)", `<code>${esc(r.llavePublica)}</code>`],
      ["Privada (descifrar)", `<code>${esc(r.llavePrivada)}</code>`],
      ["e", `<code>${esc(r.e)}</code>`]);
    if (r.p) pares.push(["p", `<code>${esc(r.p)}</code>`], ["q", `<code>${esc(r.q)}</code>`]);
  } else {
    pares.push(["Bits", r.tamanoBits + (r.bitsEfectivos ? ` (${r.bitsEfectivos} efectivos)` : "")], ["Llave (hex)", `<code>${esc(r.llave)}</code>`]);
  }
  if (r.iv) pares.push(["IV sugerido", `<code>${esc(r.iv)}</code>`]);
  return dl(pares);
}

function validacionHtml(r) {
  const extra = Object.entries(r).filter(([k]) => !["algoritmo", "valida", "mensaje", "advertencias"].includes(k));
  return `<div class="resultado ${r.valida ? "ok" : "mal"}">
      <h4>${r.valida ? "✔ Llave válida" : "✘ Llave inválida"}</h4>
      <div>${esc(r.mensaje)}</div>
      ${(r.advertencias || []).map(a => `<div>⚠ ${esc(a)}</div>`).join("")}
      ${extra.length ? dl(extra.map(([k, v]) => [k, `<code>${esc(typeof v === "object" ? JSON.stringify(v) : v)}</code>`])) : ""}
    </div>`;
}

$("btnGenerarLlave").addEventListener("click", e => conBoton(e.target, async () => {
  const r = await Api.generarLlave($("algoritmo").value, $("tamano").value);
  if (r.algoritmo === "RSA") {
    $("llave").value = r.llavePublica;
    estado.rsaPrivada = r.llavePrivada;
  } else {
    $("llave").value = r.llave;
  }
  $("detalleLlave").innerHTML = detalleLlaveHtml(r);
}));

$("btnValidarLlave").addEventListener("click", e => conBoton(e.target, async () => {
  const cuerpo = { algoritmo: $("algoritmo").value, llave: $("llave").value.trim() };
  if (cuerpo.algoritmo === "RSA") { cuerpo.llavePublica = cuerpo.llave; if (estado.rsaPrivada) cuerpo.llavePrivada = estado.rsaPrivada; }
  $("detalleLlave").innerHTML = validacionHtml(await Api.validarLlave(cuerpo));
}));

$("btnLlGenerar").addEventListener("click", e => conBoton(e.target, async () => {
  const r = await Api.generarLlave($("llAlgoritmo").value, $("llTamano").value);
  $("llResultado").innerHTML = detalleLlaveHtml(r) +
    `<div class="fila"><button class="sec chico" id="btnUsarLlave">Usar en "Cifrar"</button></div>`;
  $("btnUsarLlave").onclick = () => {
    $("algoritmo").value = r.algoritmo;
    alCambiarAlgoritmo();
    if (r.algoritmo === "HILL") $("tamano").value = r.n;
    else if (r.tamanoBits) $("tamano").value = r.tamanoBits;
    $("llave").value = r.algoritmo === "RSA" ? r.llavePublica : r.llave;
    estado.rsaPrivada = r.llavePrivada || null;
    $("detalleLlave").innerHTML = detalleLlaveHtml(r);
    document.querySelector('[data-tab="cifrar"]').click();
  };
}));

$("btnVlValidar").addEventListener("click", e => conBoton(e.target, async () => {
  const alg = $("vlAlgoritmo").value, llave = $("vlLlave").value.trim(), priv = $("vlPrivada").value.trim();
  const cuerpo = { algoritmo: alg, llave };
  if (alg === "RSA") {
    if (llave.startsWith("pub:")) cuerpo.llavePublica = llave;
    if (priv) cuerpo.llavePrivada = priv;
  }
  $("vlResultado").innerHTML = validacionHtml(await Api.validarLlave(cuerpo));
}));

// ------------------------------------------------------------------ imagen original
const zona = $("zonaArchivo");
zona.addEventListener("click", () => $("archivo").click());
$("elegirArchivo").addEventListener("click", e => { e.preventDefault(); });
zona.addEventListener("dragover", e => { e.preventDefault(); zona.classList.add("encima"); });
zona.addEventListener("dragleave", () => zona.classList.remove("encima"));
zona.addEventListener("drop", e => {
  e.preventDefault();
  zona.classList.remove("encima");
  if (e.dataTransfer.files[0]) subir(e.dataTransfer.files[0]);
});
$("archivo").addEventListener("change", () => { if ($("archivo").files[0]) subir($("archivo").files[0]); });

async function subir(archivo) {
  zona.classList.add("cargando");
  try {
    const r = await Api.subirImagen(archivo);
    aviso(`Imagen subida (id ${r.idImagen})`);
    await cargarListaImagenes();
    $("selImagen").value = r.idImagen;
    mostrarImagen(r);
  } catch (e) {
    aviso(e.message, true);
  } finally {
    zona.classList.remove("cargando");
    $("archivo").value = "";
  }
}

async function cargarListaImagenes() {
  try {
    estado.imagenes = await Api.imagenes();
  } catch (e) {
    return;
  }
  const originales = estado.imagenes.filter(i => i.origen === "ORIGINAL");
  const ops = originales.map(i => [i.idImagen, `#${i.idImagen} · ${i.nombre} (${i.ancho}×${i.alto})`]);
  const actual = $("selImagen").value;
  llenarSelect($("selImagen"), [["", "(ninguna)"], ...ops], actual);
  const todas = estado.imagenes.map(i => [i.idImagen, `#${i.idImagen} · ${i.origen === "ORIGINAL" ? "" : "↺ "}${i.nombre}`]);
  for (const id of ["pxImagen", "cmpA", "cmpB"]) llenarSelect($(id), todas, $(id).value);
}

$("btnRecargarImagenes").addEventListener("click", cargarListaImagenes);
$("selImagen").addEventListener("change", async () => {
  const id = $("selImagen").value;
  if (!id) return;
  try { mostrarImagen(await Api.imagen(id)); } catch (e) { aviso(e.message, true); }
});

function mostrarImagen(m) {
  estado.imagen = m;
  $("imgOriginal").src = Api.url(m.urls.archivo);
  $("infoImagen").innerHTML = dl([
    ["Id", m.idImagen], ["Nombre", esc(m.nombre)], ["Formato", esc(m.formato)],
    ["Dimensiones", `${m.ancho} × ${m.alto} (${(m.totalPixeles ?? m.ancho * m.alto).toLocaleString()} píxeles)`],
    ["Tamaño", kb(m.tamanoBytes)], m.bytesRgb && ["Bytes RGB", m.bytesRgb.toLocaleString()],
    m.promedioRgb && ["RGB promedio", `${m.promedioRgb.r}, ${m.promedioRgb.g}, ${m.promedioRgb.b}`],
    m.sha256Pixeles && ["SHA-256 píxeles", `<code>${m.sha256Pixeles}</code>`],
  ]);
  limpiarResultado();
}

function limpiarResultado() {
  estado.cifrada = null;
  for (const id of ["imgCifrada", "imgRecuperada"]) $(id).removeAttribute("src");
  for (const id of ["descargasCifrada", "descargasRecuperada", "infoCifrado", "validacion", "tagCifrada"]) $(id).innerHTML = "";
  $("panelDescifrar").classList.add("oculto");
}

// ------------------------------------------------------------------ cifrar / descifrar
$("btnCifrar").addEventListener("click", e => conBoton(e.target, async () => {
  if (!estado.imagen) throw new Error("Primero sube o elige una imagen.");
  const alg = $("algoritmo").value;
  if (!$("llave").value.trim()) throw new Error("Falta la llave: genera una o escríbela.");
  const cuerpo = {
    idImagen: estado.imagen.idImagen,
    algoritmo: alg,
    llave: $("llave").value.trim(),
    contenido: $("contenido").value,
  };
  if (!$("modo").disabled) cuerpo.modo = $("modo").value;
  if ($("iv").value.trim()) cuerpo.iv = $("iv").value.trim();

  const r = await Api.cifrar(cuerpo);
  // Prellenar el descifrado: simétricos usan la misma llave; RSA la privada si la generamos aquí.
  $("llaveDescifrar").value = alg === "RSA" ? (estado.rsaPrivada || "") : cuerpo.llave;
  mostrarCifrada(r);
  aviso(`Cifrada en ${r.tiempoMs} ms`);
}));

function mostrarCifrada(r) {
  estado.cifrada = r;
  $("imgRecuperada").removeAttribute("src");
  $("descargasRecuperada").innerHTML = "";
  $("validacion").innerHTML = "";
  $("imgCifrada").src = Api.url(r.urls.vista) + "?t=" + Date.now();
  $("tagCifrada").textContent = `${r.algoritmo}${r.modo ? " · " + r.modo : ""} · #${r.idCifrada}`;
  $("descargasCifrada").innerHTML = `
    <a class="boton sec chico" href="${Api.url(r.urls.vista)}" download="cifrada_${r.idCifrada}.png" target="_blank">PNG</a>
    <a class="boton sec chico" href="${Api.url(r.urls.datos)}" target="_blank">.bin</a>
    <a class="boton sec chico" href="${Api.url(r.urls.exportar)}" target="_blank">Exportar .json</a>`;
  $("infoCifrado").innerHTML = dl([
    ["Algoritmo / modo", esc(`${r.algoritmo} ${r.modo || ""}`)], ["Parámetros", esc(r.parametros)],
    ["Contenido", esc(r.contenido)], r.iv && ["IV", `<code>${esc(r.iv)}</code>`],
    ["Tamaño plano → cifrado", `${kb(r.tamanoPlano)} → ${kb(r.tamanoCifrado)}`],
    r.tiempoMs != null && ["Tiempo de cifrado", r.tiempoMs + " ms"],
    ["SHA-256 texto plano", `<code>${esc(r.sha256Plano)}</code>`],
    r.sha256Cifrado && ["SHA-256 cifrado", `<code>${esc(r.sha256Cifrado)}</code>`],
  ]);
  $("ayudaLlaveDescifrar").textContent = r.algoritmo === "RSA" ? "privada priv:n:d:p:q" : "la misma con que se cifró";
  $("ivDescifrar").value = "";
  $("ivDescifrar").disabled = !r.modo || r.modo === "ECB";
  $("panelDescifrar").classList.remove("oculto");
}

$("btnDescifrar").addEventListener("click", e => conBoton(e.target, async () => {
  const c = estado.cifrada;
  if (!c) throw new Error("No hay imagen cifrada.");
  const llave = $("llaveDescifrar").value.trim();
  if (!llave) throw new Error("Escribe la llave para descifrar.");
  try {
    const r = await Api.descifrar(c.idCifrada, llave, $("ivDescifrar").value.trim());
    $("imgRecuperada").src = Api.url(r.urls.archivo);
    $("descargasRecuperada").innerHTML = `<a class="boton sec chico" href="${Api.url(r.urls.descargar)}">Descargar</a>`;
    const v = r.validacion;
    $("validacion").innerHTML = `<div class="resultado ${v.coinciden ? "ok" : "mal"}">
      <h4>${v.coinciden ? "✔ Descifrado correcto: los SHA-256 coinciden" : "✘ Los SHA-256 NO coinciden (llave o IV incorrectos)"}</h4>
      ${dl([
        ["Se comparó", esc(v.sobre)],
        ["SHA-256 original", `<code>${v.sha256Original}</code>`],
        ["SHA-256 recuperada", `<code>${v.sha256Recuperada}</code>`],
        ["Archivos idénticos", v.archivosIdenticos ? "sí" : "no"],
        ["Tiempo de descifrado", r.tiempoMs + " ms"],
        v.nota && ["Nota", esc(v.nota)],
      ])}</div>`;
    cargarListaImagenes();
  } catch (err) {
    $("imgRecuperada").removeAttribute("src");
    $("validacion").innerHTML = `<div class="resultado mal"><h4>✘ No se pudo descifrar</h4>${esc(err.message)}</div>`;
  }
}));

// ------------------------------------------------------------------ comparar modos
$("btnComparar").addEventListener("click", e => conBoton(e.target, async () => {
  if (!estado.imagen) throw new Error("Primero sube o elige una imagen en la pestaña 1.");
  const alg = $("cmpAlgoritmo").value, tam = $("cmpTamano").value;
  const a = algo(alg);
  const k = await Api.generarLlave(alg, tam);
  const llave = alg === "RSA" ? k.llavePublica : k.llave;
  $("cmpInfo").innerHTML = dl([["Imagen", `#${estado.imagen.idImagen} · ${esc(estado.imagen.nombre)}`],
    ["Llave usada", `<code>${esc(alg === "RSA" ? llave.slice(0, 60) + "…" : llave)}</code>`]]);

  const bloque = tamanoBloque(alg, tam);
  const filas = [];
  const cont = $("cmpResultados");
  cont.innerHTML = "";

  const tarjeta = (titulo, url) => {
    const f = document.createElement("figure");
    f.innerHTML = `<figcaption>${esc(titulo)}</figcaption><div class="marco"><img alt=""></div>`;
    cont.appendChild(f);
    return cargarImg(f.querySelector("img"), url);
  };

  const imgO = await tarjeta("Original", Api.url(estado.imagen.urls.archivo));
  filas.push({ nombre: "Original", ...Metricas.calcular(imgO, bloque) });

  const modos = a.modos.length ? a.modos : [null];
  for (const modo of modos) {
    const cuerpo = { idImagen: estado.imagen.idImagen, algoritmo: alg, llave, contenido: "PIXELES" };
    if (modo) cuerpo.modo = modo;
    const r = await Api.cifrar(cuerpo);
    const img = await tarjeta(`${alg}${modo ? " · " + modo : ""}`, Api.url(r.urls.vista) + "?t=" + Date.now());
    filas.push({ nombre: `${alg}${modo ? " " + modo : ""}`, tiempo: r.tiempoMs, tamano: r.tamanoCifrado, ...Metricas.calcular(img, bloque) });
  }

  $("cmpTabla").innerHTML = `<table>
    <thead><tr><th></th><th>Tiempo</th><th>Tamaño</th><th>Entropía (máx 8)</th><th>Corr. H</th><th>Corr. V</th><th>Corr. D</th><th>Bloques repetidos${bloque ? ` (${bloque} B)` : ""}</th></tr></thead>
    <tbody>${filas.map(f => `<tr><td><b>${esc(f.nombre)}</b></td>
      <td class="num">${f.tiempo != null ? f.tiempo + " ms" : "-"}</td>
      <td class="num">${f.tamano != null ? kb(f.tamano) : "-"}</td>
      <td class="num">${fmt(f.entropia)}</td><td class="num">${fmt(f.corrH)}</td>
      <td class="num">${fmt(f.corrV)}</td><td class="num">${fmt(f.corrD)}</td>
      <td class="num">${bloque ? fmt(f.repetidos, 2) + " %" : "-"}</td></tr>`).join("")}</tbody></table>
    <p class="tenue">ECB cifra igual los bloques iguales, por eso conserva la silueta y tiene muchos bloques repetidos.
    CBC y CFB encadenan cada bloque con el anterior (y el IV), así que la imagen parece ruido.</p>`;
}));

// ------------------------------------------------------------------ historial
async function cargarHistorial() {
  try {
    const [cifs, imgs] = await Promise.all([Api.cifradas(), Api.imagenes()]);
    $("listaCifradas").innerHTML = cifs.length ? cifs.map(c => `
      <div class="item">
        <div class="marco"><img loading="lazy" src="${Api.url(c.urls.vista)}" alt=""></div>
        <div><span class="etiqueta">#${c.idCifrada}</span><b>${esc(c.algoritmo)} ${esc(c.modo || "")}</b></div>
        <div class="tenue">${esc(c.nombreOriginal || "")} · ${esc(c.contenido)} · ${kb(c.tamanoCifrado)}</div>
        <div class="tenue">${esc((c.fechaCreacion || "").replace("T", " ").slice(0, 19))}</div>
        <div class="acciones">
          <button class="sec chico" data-abrir="${c.idCifrada}">Descifrar</button>
          <a class="boton sec chico" href="${Api.url(c.urls.exportar)}" target="_blank">.json</a>
          <a class="boton sec chico" href="${Api.url(c.urls.datos)}" target="_blank">.bin</a>
          <button class="peligro chico" data-borrar-cif="${c.idCifrada}">Borrar</button>
        </div>
      </div>`).join("") : '<p class="tenue">Todavía no hay imágenes cifradas.</p>';

    $("listaImagenes").innerHTML = imgs.length ? imgs.map(i => `
      <div class="item">
        <div class="marco"><img loading="lazy" src="${Api.url(i.urls.archivo)}" alt=""></div>
        <div><span class="etiqueta">#${i.idImagen}</span><b>${esc(i.nombre)}</b></div>
        <div class="tenue">${esc(i.origen)} · ${i.ancho}×${i.alto} · ${kb(i.tamanoBytes)}</div>
        <div class="acciones">
          ${i.origen === "ORIGINAL" ? `<button class="sec chico" data-usar="${i.idImagen}">Usar</button>` : ""}
          <a class="boton sec chico" href="${Api.url(i.urls.archivo)}?descargar=true">Descargar</a>
          <button class="peligro chico" data-borrar-img="${i.idImagen}">Borrar</button>
        </div>
      </div>`).join("") : '<p class="tenue">Todavía no hay imágenes.</p>';
    cargarListaImagenes();
  } catch (e) {
    aviso(e.message, true);
  }
}

async function abrirCifrada(c) {
  if (c.idImagen) {
    try {
      const m = await Api.imagen(c.idImagen);
      estado.imagen = m;
      $("selImagen").value = m.idImagen;
      $("imgOriginal").src = Api.url(m.urls.archivo);
    } catch { $("imgOriginal").removeAttribute("src"); }
  } else {
    $("imgOriginal").removeAttribute("src");
  }
  $("llaveDescifrar").value = "";
  mostrarCifrada(c);
  document.querySelector('[data-tab="cifrar"]').click();
  $("panelDescifrar").scrollIntoView({ behavior: "smooth" });
}

document.addEventListener("click", async e => {
  const t = e.target;
  try {
    if (t.dataset.abrir) {
      abrirCifrada(await Api.get("cifradas/" + t.dataset.abrir));
    } else if (t.dataset.borrarCif) {
      if (!confirm(`¿Borrar la imagen cifrada #${t.dataset.borrarCif}?`)) return;
      await Api.borrarCifrada(t.dataset.borrarCif);
      cargarHistorial();
    } else if (t.dataset.borrarImg) {
      if (!confirm(`¿Borrar la imagen #${t.dataset.borrarImg}?`)) return;
      await Api.borrarImagen(t.dataset.borrarImg);
      cargarHistorial();
    } else if (t.dataset.usar) {
      $("selImagen").value = t.dataset.usar;
      mostrarImagen(await Api.imagen(t.dataset.usar));
      document.querySelector('[data-tab="cifrar"]').click();
    }
  } catch (err) {
    aviso(err.message, true);
  }
});

$("btnRecargarHistorial").addEventListener("click", cargarHistorial);
$("importarJson").addEventListener("change", async () => {
  const f = $("importarJson").files[0];
  if (!f) return;
  try {
    const r = await Api.importar(JSON.parse(await f.text()));
    aviso(`Importada como cifrada #${r.idCifrada}`);
    await cargarHistorial();
    abrirCifrada(r);
  } catch (e) {
    aviso(e instanceof SyntaxError ? "El archivo no es un JSON válido." : e.message, true);
  } finally {
    $("importarJson").value = "";
  }
});

// ------------------------------------------------------------------ píxeles RGB
$("btnPixeles").addEventListener("click", e => conBoton(e.target, async () => {
  const id = $("pxImagen").value;
  if (!id) throw new Error("No hay imágenes. Sube una en la pestaña 1.");
  const n = Number($("pxTam").value);
  const r = await Api.rgb(id, Number($("pxX").value) || 0, Number($("pxY").value) || 0, n, n);
  $("pxCsv").href = Api.url(`imagenes/${id}/rgb.csv`);
  $("pxInfo").innerHTML = `Imagen ${r.anchoImagen}×${r.altoImagen}. Región x=${r.x}..${r.x + r.ancho - 1}, y=${r.y}..${r.y + r.alto - 1}. Cada celda es [R, G, B].`;
  $("pxTabla").innerHTML = "<table><tr><th>y \\ x</th>" +
    Array.from({ length: r.ancho }, (_, i) => `<th>${r.x + i}</th>`).join("") + "</tr>" +
    r.pixeles.map((fila, j) => `<tr><th>${r.y + j}</th>` + fila.map(([R, G, B]) =>
      `<td><span class="muestra" style="background:rgb(${R},${G},${B})"></span>${R},${G},${B}</td>`).join("") + "</tr>").join("") +
    "</table>";
}));
$("pxImagen").addEventListener("change", () => { $("pxCsv").href = Api.url(`imagenes/${$("pxImagen").value}/rgb.csv`); });

$("btnCompararImagenes").addEventListener("click", e => conBoton(e.target, async () => {
  const r = await Api.compararImagenes($("cmpA").value, $("cmpB").value);
  const ok = r.pixelesIdenticos;
  $("cmpImgResultado").innerHTML = `<div class="resultado ${ok ? "ok" : "mal"}">
    <h4>${ok ? "✔ Los píxeles son idénticos" : "✘ Las imágenes son distintas"}</h4>
    ${dl([
      ["A", `#${r.imagenA.idImagen} · ${esc(r.imagenA.nombre)} (${r.imagenA.ancho}×${r.imagenA.alto})`],
      ["B", `#${r.imagenB.idImagen} · ${esc(r.imagenB.nombre)} (${r.imagenB.ancho}×${r.imagenB.alto})`],
      ["SHA-256 píxeles A", `<code>${r.sha256PixelesA}</code>`],
      ["SHA-256 píxeles B", `<code>${r.sha256PixelesB}</code>`],
      ["SHA-256 archivo A", `<code>${r.sha256ArchivoA}</code>`],
      ["SHA-256 archivo B", `<code>${r.sha256ArchivoB}</code>`],
      ["Archivos idénticos", r.archivosIdenticos ? "sí" : "no"],
      r.bytesRgbDiferentes != null && ["Bytes RGB diferentes", r.bytesRgbDiferentes.toLocaleString()],
    ])}</div>`;
}));

// ------------------------------------------------------------------ inicio
conectar();
