/*
  Algoritmo.java
  Algoritmos soportados por la API.
*/

package cripto.functions.cifrado;

public enum Algoritmo
{
  HILL("Clásico", true),
  DES("Simétrico", true),
  AES("Simétrico", true),
  RSA("Asimétrico", false);

  public final String tipo;
  /** true si es cifrador de bloque y acepta modos ECB/CBC/CFB. */
  public final boolean usaModos;

  Algoritmo(String tipo, boolean usaModos)
  {
    this.tipo = tipo;
    this.usaModos = usaModos;
  }

  public static Algoritmo de(String texto)
  {
    if (texto == null || texto.isBlank())
      throw new IllegalArgumentException("Falta el algoritmo (HILL, DES, AES o RSA)");
    try
    {
      return Algoritmo.valueOf(texto.trim().toUpperCase());
    }
    catch (IllegalArgumentException e)
    {
      throw new IllegalArgumentException("Algoritmo no soportado: " + texto + " (usa HILL, DES, AES o RSA)");
    }
  }
}
