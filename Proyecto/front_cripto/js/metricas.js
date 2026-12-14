/*
  metricas.js
  Métricas que se calculan en el navegador a partir de una imagen ya cargada:
  - Entropía de Shannon de los bytes RGB (máximo 8 bits; una buena cifra se acerca a 8).
  - Correlación de píxeles vecinos (horizontal, vertical y diagonal); una buena cifra se acerca a 0.
  - Porcentaje de bloques repetidos (ECB repite bloques cuando el texto plano se repite).
*/

const Metricas = {
  /** Lee los bytes RGB de un <img> ya cargado (requiere CORS, la API lo permite). */
  rgbDe(img) {
    const c = document.createElement("canvas");
    c.width = img.naturalWidth;
    c.height = img.naturalHeight;
    const ctx = c.getContext("2d", { willReadFrequently: true });
    ctx.drawImage(img, 0, 0);
    const rgba = ctx.getImageData(0, 0, c.width, c.height).data;
    const rgb = new Uint8Array((rgba.length / 4) * 3);
    for (let i = 0, j = 0; i < rgba.length; i += 4) {
      rgb[j++] = rgba[i]; rgb[j++] = rgba[i + 1]; rgb[j++] = rgba[i + 2];
    }
    return { rgb, ancho: c.width, alto: c.height };
  },

  entropia(bytes) {
    const f = new Array(256).fill(0);
    for (const b of bytes) f[b]++;
    let h = 0;
    for (const n of f) if (n) { const p = n / bytes.length; h -= p * Math.log2(p); }
    return h;
  },

  /** Correlación de Pearson entre cada píxel y su vecino (dx, dy), usando la luminancia. */
  correlacion(rgb, ancho, alto, dx, dy, muestras = 20000) {
    const lum = (x, y) => {
      const i = (y * ancho + x) * 3;
      return 0.299 * rgb[i] + 0.587 * rgb[i + 1] + 0.114 * rgb[i + 2];
    };
    const xs = [], ys = [];
    const maxX = ancho - dx, maxY = alto - dy;
    if (maxX <= 0 || maxY <= 0) return NaN;
    const total = maxX * maxY;
    const n = Math.min(muestras, total);
    for (let k = 0; k < n; k++) {
      const idx = total <= muestras ? k : Math.floor(Math.random() * total);
      const x = idx % maxX, y = Math.floor(idx / maxX);
      xs.push(lum(x, y)); ys.push(lum(x + dx, y + dy));
    }
    const m = a => a.reduce((s, v) => s + v, 0) / a.length;
    const mx = m(xs), my = m(ys);
    let num = 0, vx = 0, vy = 0;
    for (let i = 0; i < xs.length; i++) {
      const a = xs[i] - mx, b = ys[i] - my;
      num += a * b; vx += a * a; vy += b * b;
    }
    return vx && vy ? num / Math.sqrt(vx * vy) : 0;
  },

  /** % de bloques de 'tam' bytes que ya habían aparecido antes. */
  bloquesRepetidos(bytes, tam) {
    if (!tam || tam < 1) return NaN;
    const vistos = new Set();
    let total = 0, rep = 0;
    for (let i = 0; i + tam <= bytes.length; i += tam) {
      let s = "";
      for (let j = 0; j < tam; j++) s += String.fromCharCode(bytes[i + j]);
      if (vistos.has(s)) rep++; else vistos.add(s);
      total++;
    }
    return total ? (100 * rep) / total : 0;
  },

  calcular(img, tamBloque) {
    const { rgb, ancho, alto } = this.rgbDe(img);
    return {
      ancho, alto,
      entropia: this.entropia(rgb),
      corrH: this.correlacion(rgb, ancho, alto, 1, 0),
      corrV: this.correlacion(rgb, ancho, alto, 0, 1),
      corrD: this.correlacion(rgb, ancho, alto, 1, 1),
      repetidos: this.bloquesRepetidos(rgb, tamBloque),
    };
  },
};
