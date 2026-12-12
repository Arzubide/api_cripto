/*
  ImagenFunctions.java
  Todo lo relacionado con leer y reconstruir imágenes:
    - Leer BMP, PNG, JPG y JPEG (el formato se detecta por el contenido, no por el nombre)
    - Dimensiones y tamaño del archivo
    - Componentes RGB de cada píxel
    - Imagen -> secuencia de bytes RGB (lo que se cifra) y de regreso
*/

package cripto.functions;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import cripto.shared.modelos.InfoImagen;
import cripto.shared.modelos.PixelRGB;

public final class ImagenFunctions
{
  private ImagenFunctions() {}

  private static final String NO_SOPORTADO = "Formato de imagen no soportado. Usa BMP, PNG, JPG o JPEG";

  /** Imagen decodificada + sus datos básicos. */
  public record Imagen(BufferedImage pixeles, String formato, int ancho, int alto, long tamanoBytes) {}

  /** Lee el archivo de imagen (bytes) y detecta su formato real. */
  public static Imagen leer(byte[] archivo, String nombre)
  {
    try (ImageInputStream entrada = ImageIO.createImageInputStream(new ByteArrayInputStream(archivo)))
    {
      Iterator<ImageReader> lectores = ImageIO.getImageReaders(entrada);
      if (!lectores.hasNext())
        throw new IllegalArgumentException(NO_SOPORTADO);

      ImageReader lector = lectores.next();
      try
      {
        String formato = formato(lector.getFormatName(), nombre);
        lector.setInput(entrada, true, true);
        BufferedImage imagen = lector.read(0);
        return new Imagen(imagen, formato, imagen.getWidth(), imagen.getHeight(), archivo.length);
      }
      finally
      {
        lector.dispose();
      }
    }
    catch (IOException e)
    {
      throw new IllegalArgumentException("No se pudo leer la imagen: " + e.getMessage());
    }
  }

  private static String formato(String formatoReal, String nombre)
  {
    return switch (formatoReal.toLowerCase())
    {
      case "png" -> "png";
      case "bmp" -> "bmp";
      case "jpeg", "jpg" -> nombre != null && nombre.toLowerCase().endsWith(".jpeg") ? "jpeg" : "jpg";
      default -> throw new IllegalArgumentException(NO_SOPORTADO);
    };
  }

  /** Convierte los píxeles en la secuencia R,G,B,R,G,B,... (3 bytes por píxel, fila por fila). */
  public static byte[] aBytesRGB(BufferedImage imagen)
  {
    int ancho = imagen.getWidth(), alto = imagen.getHeight();
    int[] pixeles = imagen.getRGB(0, 0, ancho, alto, null, 0, ancho);
    byte[] rgb = new byte[pixeles.length * 3];

    for (int i = 0, j = 0; i < pixeles.length; i++)
    {
      int p = pixeles[i];
      rgb[j++] = (byte) (p >> 16);   // R
      rgb[j++] = (byte) (p >> 8);    // G
      rgb[j++] = (byte) p;           // B
    }
    return rgb;
  }

  /** Operación inversa: arma la imagen a partir de la secuencia R,G,B. */
  public static BufferedImage desdeBytesRGB(byte[] rgb, int ancho, int alto)
  {
    int[] pixeles = new int[ancho * alto];
    for (int i = 0, j = 0; i < pixeles.length; i++)
      pixeles[i] = ((rgb[j++] & 0xFF) << 16) | ((rgb[j++] & 0xFF) << 8) | (rgb[j++] & 0xFF);

    BufferedImage imagen = new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB);
    imagen.setRGB(0, 0, ancho, alto, pixeles, 0, ancho);
    return imagen;
  }

  /** Codifica la imagen como archivo (png, bmp, jpg). */
  public static byte[] codificar(BufferedImage imagen, String formato) throws IOException
  {
    ByteArrayOutputStream salida = new ByteArrayOutputStream();
    if (!ImageIO.write(imagen, formato.equals("jpeg") ? "jpg" : formato, salida))
      throw new IOException("No se pudo escribir la imagen en formato " + formato);
    return salida.toByteArray();
  }

  /**
   * Formato en el que se entrega la imagen descifrada.
   * BMP y PNG no pierden información. JPG sí (al volver a comprimir cambiaría los píxeles),
   * por eso una imagen JPG/JPEG se recupera como PNG con los píxeles exactos.
   */
  public static String formatoSinPerdida(String formato)
  {
    return formato.equals("bmp") ? "bmp" : "png";
  }

  /** Dimensiones, tamaño y los primeros píxeles RGB de la imagen. */
  public static InfoImagen info(Imagen imagen, String nombre, int muestra)
  {
    InfoImagen info = new InfoImagen();
    info.nombre = nombre;
    info.formato = imagen.formato();
    info.ancho = imagen.ancho();
    info.alto = imagen.alto();
    info.tamano_bytes = imagen.tamanoBytes();
    info.total_pixeles = (long) imagen.ancho() * imagen.alto();
    info.bytes_rgb = info.total_pixeles * 3;
    info.muestra_rgb = muestraRGB(imagen.pixeles(), muestra);
    return info;
  }

  public static List<PixelRGB> muestraRGB(BufferedImage imagen, int cantidad)
  {
    List<PixelRGB> pixeles = new ArrayList<>();
    int total = Math.min(cantidad, imagen.getWidth() * imagen.getHeight());
    for (int i = 0; i < total; i++)
    {
      int x = i % imagen.getWidth(), y = i / imagen.getWidth();
      pixeles.add(new PixelRGB(x, y, imagen.getRGB(x, y)));
    }
    return pixeles;
  }
}
