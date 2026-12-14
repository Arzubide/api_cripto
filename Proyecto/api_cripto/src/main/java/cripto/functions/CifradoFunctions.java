/*
  CifradoFunctions.java
  Flujo completo de cifrado y descifrado de una imagen guardada en la BD:

    cifrar:     imagen -> bytes (RGB o archivo) -> algoritmo + modo -> imagenes_cifradas
    descifrar:  imagenes_cifradas -> algoritmo + modo inverso -> imagen recuperada -> SHA-256

  Contenido que se cifra:
    PIXELES  los bytes R,G,B de cada píxel (default). Se puede visualizar la imagen cifrada
             y se ve el efecto de cada modo (ECB deja ver la silueta, CBC/CFB no).
    ARCHIVO  el archivo completo (BMP/PNG/JPG) tal como se subió. La imagen recuperada
             es idéntica byte por byte al archivo original.
*/

package cripto.functions;

import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.NoSuchElementException;

import cripto.functions.cifrado.Algoritmo;
import cripto.functions.cifrado.CifradorBloque;
import cripto.functions.cifrado.Modo;
import cripto.functions.cifrado.ModosOperacion;
import cripto.functions.cifrado.Rsa;

public final class CifradoFunctions
{
  public static final String PIXELES = "PIXELES";
  public static final String ARCHIVO = "ARCHIVO";

  private CifradoFunctions() {}

  /** Formato del archivo que se descarga en GET /cifradas/{id}/exportar y se sube en POST /cifradas/importar. */
  public record Exportacion(String version, String algoritmo, String modo, String iv, String contenido,
                            String parametros, String nombreOriginal, String formatoOriginal,
                            int ancho, int alto, Long tamanoPlano, String sha256Plano, byte[] datos) {}

  public static final String VERSION_EXPORTACION = "cripto-imagen-cifrada/1";

  // =================================================================== cifrar

  public static Map<String, Object> cifrar(int idImagen, String algoritmoTxt, String modoTxt, String llave,
                                           String ivHex, String contenidoTxt) throws SQLException
  {
    Algoritmo algoritmo = Algoritmo.de(algoritmoTxt);
    Modo modo = algoritmo.usaModos ? Modo.de(modoTxt) : null;
    String contenido = contenido(contenidoTxt);

    ImagenesBD.Imagen img = ImagenesBD.buscar(idImagen)
        .orElseThrow(() -> new NoSuchElementException("No existe la imagen " + idImagen));
    byte[] archivo = ImagenesBD.archivo(idImagen).orElseThrow();
    byte[] plano = contenido.equals(PIXELES)
        ? CodecImagen.aBytesRgb(CodecImagen.leer(archivo, img.nombre()).imagen())
        : archivo;

    long t0 = System.nanoTime();
    byte[] iv = null;
    byte[] datos;
    String parametros;
    if (algoritmo == Algoritmo.RSA)
    {
      Rsa.LlavePublica pub = LlaveFunctions.rsaPublica(llave);
      datos = Rsa.cifrar(pub, plano);
      parametros = "bits=" + pub.n().bitLength();
    }
    else
    {
      CifradorBloque c = LlaveFunctions.cifradorBloque(algoritmo, llave);
      if (modo.usaIv())
        iv = ivHex == null || ivHex.isBlank() ? LlaveFunctions.ivAleatorio(c.tamanoBloque()) : iv(ivHex, c.tamanoBloque());
      datos = ModosOperacion.cifrar(c, modo, iv, plano);
      parametros = algoritmo == Algoritmo.HILL ? "n=" + c.tamanoBloque() : "bits=" + LlaveFunctions.llaveSimetrica(algoritmo, llave).length * 8;
    }
    long tiempoMs = (System.nanoTime() - t0) / 1_000_000;

    CifradasBD.Cifrada meta = new CifradasBD.Cifrada(0, idImagen, algoritmo.name(), modo == null ? null : modo.name(), iv,
        contenido, parametros, img.nombre(), img.formato(), img.ancho(), img.alto(), datos.length,
        (long) plano.length, HashFunctions.sha256(plano), null);
    int id = CifradasBD.insertar(meta, datos);

    Map<String, Object> r = describir(CifradasBD.buscar(id).orElseThrow());
    r.put("tiempoMs", tiempoMs);
    r.put("sha256Cifrado", HashFunctions.sha256(datos));
    return r;
  }

  // =================================================================== descifrar

  public static Map<String, Object> descifrar(int idCifrada, String llave, String ivHex) throws SQLException
  {
    CifradasBD.Cifrada meta = CifradasBD.buscar(idCifrada)
        .orElseThrow(() -> new NoSuchElementException("No existe la imagen cifrada " + idCifrada));
    byte[] datos = CifradasBD.datos(idCifrada).orElseThrow();
    Algoritmo algoritmo = Algoritmo.valueOf(meta.algoritmo());

    long t0 = System.nanoTime();
    byte[] plano;
    if (algoritmo == Algoritmo.RSA)
    {
      plano = Rsa.descifrar(LlaveFunctions.rsaPrivada(llave), datos);
    }
    else
    {
      Modo modo = Modo.valueOf(meta.modo());
      CifradorBloque c = LlaveFunctions.cifradorBloque(algoritmo, llave);
      byte[] iv = null;
      if (modo.usaIv())
      {
        iv = ivHex == null || ivHex.isBlank() ? meta.iv() : iv(ivHex, c.tamanoBloque());
        if (iv == null || iv.length != c.tamanoBloque())
          throw new IllegalArgumentException("El IV debe medir " + c.tamanoBloque() + " bytes para esta llave");
      }
      plano = ModosOperacion.descifrar(c, modo, iv, datos);
    }
    long tiempoMs = (System.nanoTime() - t0) / 1_000_000;

    // Reconstruir la imagen
    String nombreBase = quitarExtension(meta.nombreOriginal() != null ? meta.nombreOriginal() : "imagen_" + idCifrada);
    String formato;
    byte[] archivo;
    int ancho, alto;
    if (meta.contenido().equals(PIXELES))
    {
      if (plano.length != (long) meta.ancho() * meta.alto() * 3)
        throw new IllegalArgumentException("El resultado no tiene el tamaño de la imagen (" + meta.ancho() + "x" + meta.alto()
                                           + "): la llave o el IV son incorrectos");
      formato = CodecImagen.formatoSinPerdida(meta.formatoOriginal());
      archivo = CodecImagen.codificar(CodecImagen.deBytesRgb(plano, meta.ancho(), meta.alto()), formato);
      ancho = meta.ancho();
      alto = meta.alto();
    }
    else
    {
      CodecImagen.ImagenLeida leida;
      try
      {
        leida = CodecImagen.leer(plano, meta.nombreOriginal());
      }
      catch (IllegalArgumentException e)
      {
        throw new IllegalArgumentException("Lo descifrado no es una imagen válida: la llave o el IV son incorrectos");
      }
      formato = leida.formato();
      archivo = plano;
      ancho = leida.imagen().getWidth();
      alto = leida.imagen().getHeight();
    }
    String nombre = "recuperada_" + nombreBase + "." + formato;
    int idRecuperada = ImagenesBD.insertar(nombre, formato, ancho, alto, "DESCIFRADA", archivo);

    Map<String, Object> r = new LinkedHashMap<>();
    r.put("idCifrada", idCifrada);
    r.put("idImagenRecuperada", idRecuperada);
    r.put("nombre", nombre);
    r.put("formato", formato);
    r.put("ancho", ancho);
    r.put("alto", alto);
    r.put("tamanoBytes", archivo.length);
    r.put("tiempoMs", tiempoMs);
    r.put("validacion", validacion(meta, plano, archivo));
    r.put("urls", Map.of("archivo", "imagenes/" + idRecuperada + "/archivo",
                         "descargar", "imagenes/" + idRecuperada + "/archivo?descargar=true"));
    return r;
  }

  /** Compara con SHA-256 la imagen original contra la recuperada. */
  private static Map<String, Object> validacion(CifradasBD.Cifrada meta, byte[] plano, byte[] archivoRecuperado) throws SQLException
  {
    Map<String, Object> v = new LinkedHashMap<>();
    String hashRecuperada = HashFunctions.sha256(plano);
    boolean pixeles = meta.contenido().equals(PIXELES);
    v.put("algoritmoHash", "SHA-256");
    v.put("sobre", pixeles ? "bytes RGB de la imagen" : "archivo completo");
    v.put("sha256Original", meta.sha256Plano());
    v.put("sha256Recuperada", hashRecuperada);
    v.put("coinciden", hashRecuperada.equals(meta.sha256Plano()));

    if (meta.idImagen() != null)
    {
      var original = ImagenesBD.archivo(meta.idImagen());
      if (original.isPresent())
      {
        String a = HashFunctions.sha256(original.get());
        String b = HashFunctions.sha256(archivoRecuperado);
        v.put("sha256ArchivoOriginal", a);
        v.put("sha256ArchivoRecuperado", b);
        v.put("archivosIdenticos", a.equals(b));
      }
    }
    if (pixeles)
      v.put("nota", "Se cifraron los píxeles, así que se comparan los bytes RGB. El archivo recuperado se vuelve a codificar"
                    + " (JPG se guarda como PNG para no perder calidad), por eso el hash del archivo puede ser distinto"
                    + " aunque la imagen sea idéntica. Para que el archivo sea idéntico byte a byte cifra con contenido=ARCHIVO.");
    return v;
  }

  // =================================================================== exportar / importar

  public static Exportacion exportar(int idCifrada) throws SQLException
  {
    CifradasBD.Cifrada m = CifradasBD.buscar(idCifrada)
        .orElseThrow(() -> new NoSuchElementException("No existe la imagen cifrada " + idCifrada));
    byte[] datos = CifradasBD.datos(idCifrada).orElseThrow();
    return new Exportacion(VERSION_EXPORTACION, m.algoritmo(), m.modo(), m.iv() == null ? null : Hex.de(m.iv()),
                           m.contenido(), m.parametros(), m.nombreOriginal(), m.formatoOriginal(),
                           m.ancho(), m.alto(), m.tamanoPlano(), m.sha256Plano(), datos);
  }

  public static Map<String, Object> importar(Exportacion e) throws SQLException
  {
    if (e == null || e.datos() == null || e.datos().length == 0)
      throw new IllegalArgumentException("El archivo exportado no trae datos cifrados");
    Algoritmo algoritmo = Algoritmo.de(e.algoritmo());
    Modo modo = algoritmo.usaModos ? Modo.de(e.modo()) : null;
    byte[] iv = null;
    if (modo != null && modo.usaIv())
      iv = Hex.aBytes(e.iv(), "el IV");
    String formato = e.formatoOriginal() == null ? "" : e.formatoOriginal().toLowerCase(Locale.ROOT);
    if (!CodecImagen.FORMATOS.contains(formato))
      throw new IllegalArgumentException("formatoOriginal debe ser bmp, png, jpg o jpeg");
    if (e.ancho() <= 0 || e.alto() <= 0)
      throw new IllegalArgumentException("ancho y alto deben ser positivos");
    CifradasBD.Cifrada meta = new CifradasBD.Cifrada(0, null, algoritmo.name(), modo == null ? null : modo.name(), iv,
        contenido(e.contenido()), e.parametros(), e.nombreOriginal(), formato, e.ancho(), e.alto(), e.datos().length,
        e.tamanoPlano(), e.sha256Plano(), null);
    int id = CifradasBD.insertar(meta, e.datos());
    return describir(CifradasBD.buscar(id).orElseThrow());
  }

  // =================================================================== consultas

  public static Map<String, Object> describir(CifradasBD.Cifrada m)
  {
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("idCifrada", m.idCifrada());
    r.put("idImagen", m.idImagen());
    r.put("algoritmo", m.algoritmo());
    r.put("modo", m.modo());
    r.put("iv", m.iv() == null ? null : Hex.de(m.iv()));
    r.put("contenido", m.contenido());
    r.put("parametros", m.parametros());
    r.put("nombreOriginal", m.nombreOriginal());
    r.put("formatoOriginal", m.formatoOriginal());
    r.put("ancho", m.ancho());
    r.put("alto", m.alto());
    r.put("tamanoPlano", m.tamanoPlano());
    r.put("tamanoCifrado", m.tamanoBytes());
    r.put("sha256Plano", m.sha256Plano());
    r.put("fechaCreacion", m.fechaCreacion());
    String base = "cifradas/" + m.idCifrada();
    Map<String, String> urls = new LinkedHashMap<>();
    urls.put("vista", base + "/vista");
    urls.put("datos", base + "/datos");
    urls.put("exportar", base + "/exportar");
    urls.put("descifrar", base + "/descifrar");
    r.put("urls", urls);
    return r;
  }

  public static List<Map<String, Object>> listar(Integer idImagen) throws SQLException
  {
    return CifradasBD.listar(idImagen).stream().map(CifradoFunctions::describir).toList();
  }

  /** PNG que muestra los bytes cifrados como píxeles. */
  public static byte[] vista(int idCifrada) throws SQLException
  {
    CifradasBD.Cifrada m = CifradasBD.buscar(idCifrada)
        .orElseThrow(() -> new NoSuchElementException("No existe la imagen cifrada " + idCifrada));
    byte[] datos = CifradasBD.datos(idCifrada).orElseThrow();
    boolean pixeles = m.contenido().equals(PIXELES);
    return CodecImagen.codificar(
        CodecImagen.visualizar(datos, pixeles ? m.ancho() : null, pixeles ? m.alto() : null), "png");
  }

  // =================================================================== auxiliares

  private static String contenido(String texto)
  {
    if (texto == null || texto.isBlank())
      return PIXELES;
    String c = texto.trim().toUpperCase(Locale.ROOT);
    if (!c.equals(PIXELES) && !c.equals(ARCHIVO))
      throw new IllegalArgumentException("contenido debe ser PIXELES o ARCHIVO");
    return c;
  }

  private static byte[] iv(String hex, int tamanoBloque)
  {
    byte[] iv = Hex.aBytes(hex, "el IV");
    if (iv.length != tamanoBloque)
      throw new IllegalArgumentException("El IV debe medir " + tamanoBloque + " bytes (" + tamanoBloque * 2
                                         + " dígitos hex); mide " + iv.length);
    return iv;
  }

  private static String quitarExtension(String nombre)
  {
    int punto = nombre.lastIndexOf('.');
    return punto > 0 ? nombre.substring(0, punto) : nombre;
  }
}
