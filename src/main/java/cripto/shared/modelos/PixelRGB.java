/*
  PixelRGB.java
  Componentes R, G y B (0-255) de un píxel en la posición (x, y).
*/

package cripto.shared.modelos;

public class PixelRGB
{
  public int x;
  public int y;
  public int r;
  public int g;
  public int b;

  public PixelRGB(int x, int y, int rgb)
  {
    this.x = x;
    this.y = y;
    this.r = (rgb >> 16) & 0xFF;
    this.g = (rgb >> 8) & 0xFF;
    this.b = rgb & 0xFF;
  }
}
