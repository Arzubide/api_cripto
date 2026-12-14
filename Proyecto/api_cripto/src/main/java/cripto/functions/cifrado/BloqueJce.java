/*
  BloqueJce.java
  AES o DES usando la primitiva de bloque de Java (javax.crypto) en "ECB/NoPadding",
  que equivale a aplicar la función de cifrado a UN solo bloque.
  El encadenamiento (CBC/CFB) y el relleno NO los hace Java: los hace ModosOperacion.
*/

package cripto.functions.cifrado;

import java.security.GeneralSecurityException;
import javax.crypto.Cipher;
import javax.crypto.spec.SecretKeySpec;

public class BloqueJce implements CifradorBloque
{
  private final int tamanoBloque;
  private final Cipher cifrar;
  private final Cipher descifrar;

  public BloqueJce(String algoritmo, byte[] llave)
  {
    try
    {
      SecretKeySpec spec = new SecretKeySpec(llave, algoritmo);
      cifrar = Cipher.getInstance(algoritmo + "/ECB/NoPadding");
      cifrar.init(Cipher.ENCRYPT_MODE, spec);
      descifrar = Cipher.getInstance(algoritmo + "/ECB/NoPadding");
      descifrar.init(Cipher.DECRYPT_MODE, spec);
      tamanoBloque = cifrar.getBlockSize();
    }
    catch (GeneralSecurityException e)
    {
      throw new IllegalArgumentException("Llave " + algoritmo + " inválida: " + e.getMessage(), e);
    }
  }

  @Override
  public int tamanoBloque()
  {
    return tamanoBloque;
  }

  @Override
  public void cifrarBloque(byte[] in, int inOff, byte[] out, int outOff)
  {
    try
    {
      cifrar.update(in, inOff, tamanoBloque, out, outOff);
    }
    catch (GeneralSecurityException e)
    {
      throw new IllegalStateException(e);
    }
  }

  @Override
  public void descifrarBloque(byte[] in, int inOff, byte[] out, int outOff)
  {
    try
    {
      descifrar.update(in, inOff, tamanoBloque, out, outOff);
    }
    catch (GeneralSecurityException e)
    {
      throw new IllegalStateException(e);
    }
  }
}
