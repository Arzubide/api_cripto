/*
  Modo.java
  Modos de operación de los cifradores de bloque.
    ECB: cada bloque se cifra por separado (no usa IV).
    CBC, CFB: encadenan bloques y necesitan un vector de inicialización (IV).
*/

package cripto.functions.algorithms;

public enum Modo
{
  ECB(false),
  CBC(true),
  CFB(true);

  public final boolean usaIV;

  Modo(boolean usaIV)
  {
    this.usaIV = usaIV;
  }

  /** Convierte el parámetro ?modo=... en un Modo, o lanza error 400. */
  public static Modo desde(String valor)
  {
    if (valor == null || valor.isBlank())
      throw new IllegalArgumentException("Se debe indicar el modo de operación: ?modo=ECB, CBC o CFB");
    try
    {
      return valueOf(valor.trim().toUpperCase());
    }
    catch (IllegalArgumentException e)
    {
      throw new IllegalArgumentException("Modo de operación no válido: " + valor + ". Usa ECB, CBC o CFB");
    }
  }
}
