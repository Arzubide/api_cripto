/*
  Modo.java
  Modos de operación para cifradores de bloque.
*/

package cripto.functions.cifrado;

public enum Modo
{
  ECB("Electronic Codebook: C_i = E(P_i). Bloques iguales producen bloques cifrados iguales (no usa IV)."),
  CBC("Cipher Block Chaining: C_i = E(P_i XOR C_{i-1}), C_0 = IV. Requiere relleno."),
  CFB("Cipher Feedback: C_i = P_i XOR E(C_{i-1}), C_0 = IV. Funciona como cifrador de flujo, sin relleno.");

  public final String descripcion;

  Modo(String descripcion)
  {
    this.descripcion = descripcion;
  }

  public boolean usaIv()
  {
    return this != ECB;
  }

  public static Modo de(String texto)
  {
    if (texto == null || texto.isBlank())
      throw new IllegalArgumentException("Falta el modo de operación (ECB, CBC o CFB)");
    try
    {
      return Modo.valueOf(texto.trim().toUpperCase());
    }
    catch (IllegalArgumentException e)
    {
      throw new IllegalArgumentException("Modo no soportado: " + texto + " (usa ECB, CBC o CFB)");
    }
  }
}
