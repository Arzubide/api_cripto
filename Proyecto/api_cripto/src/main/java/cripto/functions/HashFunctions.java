/*
  HashFunctions.java
  SHA-256 para validar que la imagen recuperada es idéntica a la original.
*/

package cripto.functions;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class HashFunctions
{
  private HashFunctions() {}

  public static String sha256(byte[] datos)
  {
    try
    {
      return Hex.de(MessageDigest.getInstance("SHA-256").digest(datos));
    }
    catch (NoSuchAlgorithmException e)
    {
      throw new IllegalStateException(e);
    }
  }
}
