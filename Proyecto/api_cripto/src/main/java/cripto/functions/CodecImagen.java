/*
  CodecImagen.java
  Lectura de imágenes (BMP, PNG, JPG, JPEG) y conversión imagen <-> secuencia de bytes.
  Cada píxel aporta 3 bytes de texto plano en orden R, G, B, fila por fila.
*/

package cripto.functions;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Iterator;
import java.util.Locale;
import java.util.Set;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

public final class CodecImagen
{
  public static final Set<String> FORMATOS = Set.of("bmp", "png", "jpg", "jpeg");

  private CodecImagen() {}

  /** Imagen decodificada más el formato real detectado por su contenido. */
  public record ImagenLeida(BufferedImage imagen, String formato) {}

  /**
   * Decodifica los bytes de un archivo. El formato se detecta por el contenido;
   * el nombre del archivo solo decide entre "jpg" y "jpeg".
   */
  public static ImagenLeida leer(byte[] archivo, String nombre)
  {
    if (archivo == null || archivo.length == 0)
      throw new IllegalArgumentException("El archivo está vacío");
    try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(archivo)))
    {
      Iterator<ImageReader> lectores = ImageIO.getImageReaders(in);
      if (!lectores.hasNext())
        throw new IllegalArgumentException("El archivo no es una imagen BMP, PNG, JPG o JPEG");
      ImageReader lector = lectores.next();
      String formato = lector.getFormatName().toLowerCase(Locale.ROOT);
      if (formato.equals("jpeg"))
        formato = extension(nombre).equals("jpeg") ? "jpeg" : "jpg";
      if (!FORMATOS.contains(formato))
        throw new IllegalArgumentException("Formato no soportado: " + formato + " (usa BMP, PNG, JPG o JPEG)");
      lector.setInput(in);
      BufferedImage img = lector.read(0);
      lector.dispose();
      return new ImagenLeida(img, formato);
    }
    catch (IOException e)
    {
      throw new IllegalArgumentException("No se pudo leer la imagen: " + e.getMessage());
    }
  }

  public static String extension(String nombre)
  {
    if (nombre == null)
      return "";
    int punto = nombre.lastIndexOf('.');
    return punto < 0 ? "" : nombre.substring(punto + 1).toLowerCase(Locale.ROOT);
  }

  /** Convierte la imagen en una secuencia de bytes R,G,B (fila por fila). */
  public static byte[] aBytesRgb(BufferedImage img)
  {
    int w = img.getWidth(), h = img.getHeight();
    int[] fila = new int[w];
    byte[] out = new byte[w * h * 3];
    int k = 0;
    for (int y = 0; y < h; y++)
    {
      img.getRGB(0, y, w, 1, fila, 0, w);
      for (int x = 0; x < w; x++)
      {
        int rgb = fila[x];
        out[k++] = (byte) (rgb >> 16); // R
        out[k++] = (byte) (rgb >> 8);  // G
        out[k++] = (byte) rgb;         // B
      }
    }
    return out;
  }

  /** Reconstruye una imagen w×h a partir de bytes R,G,B. Si faltan bytes, se rellenan con negro. */
  public static BufferedImage deBytesRgb(byte[] datos, int w, int h)
  {
    BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
    int[] fila = new int[w];
    int k = 0;
    for (int y = 0; y < h; y++)
    {
      for (int x = 0; x < w; x++)
      {
        int r = k < datos.length ? datos[k] & 0xFF : 0; k++;
        int g = k < datos.length ? datos[k] & 0xFF : 0; k++;
        int b = k < datos.length ? datos[k] & 0xFF : 0; k++;
        fila[x] = (r << 16) | (g << 8) | b;
      }
      img.setRGB(0, y, w, 1, fila, 0, w);
    }
    return img;
  }

  /**
   * Dibuja bytes arbitrarios (por ejemplo, datos cifrados) como imagen RGB.
   * Si se conocen ancho y alto se usan; si no, se arma una imagen casi cuadrada.
   */
  public static BufferedImage visualizar(byte[] datos, Integer ancho, Integer alto)
  {
    if (ancho != null && alto != null && (long) ancho * alto * 3 <= datos.length)
      return deBytesRgb(datos, ancho, alto);
    int pixeles = Math.max(1, (datos.length + 2) / 3);
    int w = (int) Math.ceil(Math.sqrt(pixeles));
    int h = (pixeles + w - 1) / w;
    return deBytesRgb(datos, w, h);
  }

  /** Codifica la imagen en el formato indicado (png, bmp, jpg). */
  public static byte[] codificar(BufferedImage img, String formato)
  {
    try
    {
      ByteArrayOutputStream out = new ByteArrayOutputStream();
      String f = formato.equals("jpeg") ? "jpg" : formato;
      if (!ImageIO.write(img, f, out))
        throw new IllegalStateException("No hay escritor de imágenes para " + formato);
      return out.toByteArray();
    }
    catch (IOException e)
    {
      throw new UncheckedIOException(e);
    }
  }

  /**
   * Formato con el que se guarda una imagen recuperada a partir de sus píxeles.
   * JPG/JPEG tienen pérdida: volver a comprimir cambiaría los píxeles, así que se usa PNG.
   */
  public static String formatoSinPerdida(String formatoOriginal)
  {
    return formatoOriginal.equals("bmp") ? "bmp" : "png";
  }

  public static String tipoMime(String formato)
  {
    return switch (formato)
    {
      case "png" -> "image/png";
      case "bmp" -> "image/bmp";
      case "jpg", "jpeg" -> "image/jpeg";
      default -> "application/octet-stream";
    };
  }
}
