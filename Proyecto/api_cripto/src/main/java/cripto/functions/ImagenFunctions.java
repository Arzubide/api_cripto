/*
  ImagenFunctions.java
  Carga de imágenes y consulta de sus propiedades: metadatos,
  componentes RGB de cada píxel y hash SHA-256.
*/

package cripto.functions;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

public final class ImagenFunctions
{
  /** Tamaño máximo del archivo que se acepta (30 MB). */
  public static final int MAX_BYTES = 30 * 1024 * 1024;
  /** Máximo de píxeles (25 MP = 75 MB de bytes RGB) para no agotar la memoria de Tomcat. */
  public static final long MAX_PIXELES = 25_000_000L;
  /** Máximo de píxeles que regresa GET /imagenes/{id}/rgb en JSON. */
  public static final int MAX_PIXELES_RGB = 65_536;

  private ImagenFunctions() {}

  public record Archivo(ImagenesBD.Imagen imagen, byte[] bytes) {}

  /** Valida la imagen subida, la guarda como ORIGINAL y regresa sus metadatos. */
  public static Map<String, Object> subir(String nombre, byte[] archivo) throws SQLException
  {
    if (archivo == null || archivo.length == 0)
      throw new IllegalArgumentException("No se recibió ningún archivo (campo 'archivo' del formulario)");
    if (archivo.length > MAX_BYTES)
      throw new IllegalArgumentException("El archivo excede " + (MAX_BYTES / 1024 / 1024) + " MB");
    String ext = CodecImagen.extension(nombre);
    if (!ext.isEmpty() && !CodecImagen.FORMATOS.contains(ext))
      throw new IllegalArgumentException("Extensión no soportada: ." + ext + " (usa .bmp, .png, .jpg o .jpeg)");
    CodecImagen.ImagenLeida leida = CodecImagen.leer(archivo, nombre);
    BufferedImage img = leida.imagen();
    if ((long) img.getWidth() * img.getHeight() > MAX_PIXELES)
      throw new IllegalArgumentException("La imagen excede " + MAX_PIXELES / 1_000_000 + " megapíxeles");
    String nombreFinal = nombre == null || nombre.isBlank() ? "imagen." + leida.formato() : nombre;
    int id = ImagenesBD.insertar(nombreFinal, leida.formato(), img.getWidth(), img.getHeight(), "ORIGINAL", archivo);
    return metadatos(id);
  }

  public static Archivo archivo(int id) throws SQLException
  {
    ImagenesBD.Imagen img = ImagenesBD.buscar(id).orElseThrow(() -> new NoSuchElementException("No existe la imagen " + id));
    return new Archivo(img, ImagenesBD.archivo(id).orElseThrow());
  }

  /** Dimensiones, tamaño en bytes, formato, hashes y resumen RGB. */
  public static Map<String, Object> metadatos(int id) throws SQLException
  {
    Archivo a = archivo(id);
    BufferedImage img = CodecImagen.leer(a.bytes(), a.imagen().nombre()).imagen();
    byte[] rgb = CodecImagen.aBytesRgb(img);
    Map<String, Object> r = describir(a.imagen());
    r.put("totalPixeles", (long) img.getWidth() * img.getHeight());
    r.put("bytesRgb", rgb.length);
    r.put("tieneTransparencia", img.getColorModel().hasAlpha());
    r.put("sha256Archivo", HashFunctions.sha256(a.bytes()));
    r.put("sha256Pixeles", HashFunctions.sha256(rgb));
    r.put("promedioRgb", promedio(rgb));
    return r;
  }

  public static Map<String, Object> describir(ImagenesBD.Imagen i)
  {
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("idImagen", i.idImagen());
    r.put("nombre", i.nombre());
    r.put("formato", i.formato());
    r.put("ancho", i.ancho());
    r.put("alto", i.alto());
    r.put("tamanoBytes", i.tamanoBytes());
    r.put("origen", i.origen());
    r.put("fechaCreacion", i.fechaCreacion());
    String base = "imagenes/" + i.idImagen();
    r.put("urls", Map.of("archivo", base + "/archivo", "rgb", base + "/rgb", "rgbCsv", base + "/rgb.csv"));
    return r;
  }

  public static List<Map<String, Object>> listar(String origen) throws SQLException
  {
    if (origen != null && !origen.equalsIgnoreCase("ORIGINAL") && !origen.equalsIgnoreCase("DESCIFRADA"))
      throw new IllegalArgumentException("origen debe ser ORIGINAL o DESCIFRADA");
    return ImagenesBD.listar(origen == null ? null : origen.toUpperCase()).stream().map(ImagenFunctions::describir).toList();
  }

  /**
   * Componentes RGB de una región de la imagen: pixeles[fila][columna] = [R, G, B].
   * Por default regresa la imagen completa si cabe en MAX_PIXELES_RGB.
   */
  public static Map<String, Object> rgb(int id, int x, int y, Integer ancho, Integer alto) throws SQLException
  {
    Archivo a = archivo(id);
    BufferedImage img = CodecImagen.leer(a.bytes(), a.imagen().nombre()).imagen();
    int w = ancho != null ? ancho : img.getWidth() - x;
    int h = alto != null ? alto : img.getHeight() - y;
    if (x < 0 || y < 0 || w <= 0 || h <= 0 || x + w > img.getWidth() || y + h > img.getHeight())
      throw new IllegalArgumentException("La región (" + x + "," + y + "," + w + "x" + h + ") se sale de la imagen "
                                         + img.getWidth() + "x" + img.getHeight());
    if ((long) w * h > MAX_PIXELES_RGB)
      throw new IllegalArgumentException("La región tiene " + (long) w * h + " píxeles; el máximo en JSON es " + MAX_PIXELES_RGB
                                         + ". Pide una región más chica (x, y, ancho, alto) o descarga rgb.csv");
    int[][][] pix = new int[h][w][3];
    for (int j = 0; j < h; j++)
      for (int i = 0; i < w; i++)
      {
        int v = img.getRGB(x + i, y + j);
        pix[j][i][0] = (v >> 16) & 0xFF;
        pix[j][i][1] = (v >> 8) & 0xFF;
        pix[j][i][2] = v & 0xFF;
      }
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("idImagen", id);
    r.put("anchoImagen", img.getWidth());
    r.put("altoImagen", img.getHeight());
    r.put("x", x);
    r.put("y", y);
    r.put("ancho", w);
    r.put("alto", h);
    r.put("pixeles", pix);
    return r;
  }

  /** Escribe todos los píxeles como CSV: x,y,r,g,b */
  public static void rgbCsv(int id, OutputStream salida) throws SQLException, IOException
  {
    Archivo a = archivo(id);
    BufferedImage img = CodecImagen.leer(a.bytes(), a.imagen().nombre()).imagen();
    PrintWriter out = new PrintWriter(new OutputStreamWriter(salida, StandardCharsets.UTF_8), false);
    out.print("x,y,r,g,b\n");
    for (int y = 0; y < img.getHeight(); y++)
      for (int x = 0; x < img.getWidth(); x++)
      {
        int v = img.getRGB(x, y);
        out.print(x + "," + y + "," + ((v >> 16) & 0xFF) + "," + ((v >> 8) & 0xFF) + "," + (v & 0xFF) + "\n");
      }
    out.flush();
  }

  /** Compara dos imágenes con SHA-256 (archivo y píxeles). */
  public static Map<String, Object> comparar(int idA, int idB) throws SQLException
  {
    Archivo a = archivo(idA), b = archivo(idB);
    byte[] rgbA = CodecImagen.aBytesRgb(CodecImagen.leer(a.bytes(), a.imagen().nombre()).imagen());
    byte[] rgbB = CodecImagen.aBytesRgb(CodecImagen.leer(b.bytes(), b.imagen().nombre()).imagen());
    String fa = HashFunctions.sha256(a.bytes()), fb = HashFunctions.sha256(b.bytes());
    String pa = HashFunctions.sha256(rgbA), pb = HashFunctions.sha256(rgbB);
    long diferentes = 0;
    if (rgbA.length == rgbB.length)
      for (int i = 0; i < rgbA.length; i++)
        if (rgbA[i] != rgbB[i])
          diferentes++;
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("imagenA", describir(a.imagen()));
    r.put("imagenB", describir(b.imagen()));
    r.put("mismasDimensiones", a.imagen().ancho() == b.imagen().ancho() && a.imagen().alto() == b.imagen().alto());
    r.put("sha256ArchivoA", fa);
    r.put("sha256ArchivoB", fb);
    r.put("archivosIdenticos", fa.equals(fb));
    r.put("sha256PixelesA", pa);
    r.put("sha256PixelesB", pb);
    r.put("pixelesIdenticos", pa.equals(pb));
    if (rgbA.length == rgbB.length)
      r.put("bytesRgbDiferentes", diferentes);
    return r;
  }

  private static Map<String, Double> promedio(byte[] rgb)
  {
    long r = 0, g = 0, b = 0;
    for (int i = 0; i < rgb.length; i += 3)
    {
      r += rgb[i] & 0xFF;
      g += rgb[i + 1] & 0xFF;
      b += rgb[i + 2] & 0xFF;
    }
    double n = Math.max(1, rgb.length / 3);
    return Map.of("r", Math.round(r / n * 100) / 100.0, "g", Math.round(g / n * 100) / 100.0, "b", Math.round(b / n * 100) / 100.0);
  }
}
