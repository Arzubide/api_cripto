/*
  Hex.java
  Conversión byte[] <-> texto hexadecimal (las llaves e IV viajan así en JSON).
*/

package cripto.functions;

import java.util.HexFormat;

public final class Hex
{
  private Hex() {}

  public static String de(byte[] datos)
  {
    return HexFormat.of().formatHex(datos);
  }

  /** Acepta mayúsculas/minúsculas y separadores (espacios, ':' o '-'). */
  public static byte[] aBytes(String texto, String queEs)
  {
    if (texto == null || texto.isBlank())
      throw new IllegalArgumentException("Falta " + queEs);
    String limpio = texto.replaceAll("[\\s:\\-]", "");
    if (limpio.startsWith("0x") || limpio.startsWith("0X"))
      limpio = limpio.substring(2);
    if (limpio.length() % 2 != 0 || !limpio.matches("[0-9a-fA-F]+"))
      throw new IllegalArgumentException(queEs + " debe estar en hexadecimal (pares de dígitos 0-9, a-f)");
    return HexFormat.of().parseHex(limpio);
  }
}
