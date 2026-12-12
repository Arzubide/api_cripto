/*
  InfoImagen.java
  Datos de la imagen leída: dimensiones, tamaño, formato y muestra de píxeles RGB.
*/

package cripto.shared.modelos;

import java.util.List;

public class InfoImagen
{
  public String nombre;
  public String formato;
  public int ancho;
  public int alto;
  public long tamano_bytes;     // tamaño del archivo
  public long total_pixeles;
  public long bytes_rgb;        // ancho * alto * 3 (secuencia que se cifra)
  public List<PixelRGB> muestra_rgb;
}
