/*
  Base64Util.java
  Conversión Base64 <-> bytes que usan todos los algoritmos (imágenes, datos cifrados, IV).
  Acepta también el formato "data URL" que genera el navegador:
    data:image/png;base64,iVBORw0KGgo...
*/

package cripto.shared;

import java.util.Base64;

public final class Base64Util
{
  private Base64Util() {}

  public static byte[] decodificar(String texto, String campo)
  {
    if (texto == null || texto.isBlank())
      throw new IllegalArgumentException("Se debe enviar el campo \"" + campo + "\" en Base64");

    String limpio = texto.trim();
    if (limpio.startsWith("data:") && limpio.contains(","))
      limpio = limpio.substring(limpio.indexOf(',') + 1);
    limpio = limpio.replaceAll("\\s", "");

    try
    {
      return Base64.getDecoder().decode(limpio);
    }
    catch (IllegalArgumentException e)
    {
      throw new IllegalArgumentException("El campo \"" + campo + "\" no es Base64 válido");
    }
  }

  public static String codificar(byte[] datos)
  {
    return datos == null ? null : Base64.getEncoder().encodeToString(datos);
  }
}
