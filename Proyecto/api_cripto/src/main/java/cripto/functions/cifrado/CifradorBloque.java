/*
  CifradorBloque.java
  Primitiva de cifrado por bloques "pura" (sin modo de operación).
  Los modos ECB, CBC y CFB están en ModosOperacion, así Hill, DES y AES
  comparten exactamente la misma lógica de encadenamiento.
*/

package cripto.functions.cifrado;

public interface CifradorBloque
{
  /** Tamaño de bloque en bytes (AES = 16, DES = 8, Hill = n). */
  int tamanoBloque();

  /** Cifra exactamente un bloque: in[inOff .. inOff+tamanoBloque) -> out[outOff ..) */
  void cifrarBloque(byte[] in, int inOff, byte[] out, int outOff);

  /** Descifra exactamente un bloque. */
  void descifrarBloque(byte[] in, int inOff, byte[] out, int outOff);
}
