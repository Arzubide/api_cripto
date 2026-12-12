/*
  AES.java
  Basado en EjemploAES.java (cifrado de texto), aplicado a la secuencia de bytes RGB de una imagen.
    - Bloque de 16 bytes (128 bits)
    - Llave FIJA de 32 bytes (AES-256): los bytes 0x00, 0x01, ..., 0x1F
      En Base64: AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=

  Modos de operación:
    ECB: C_i = E_k(P_i)
         Cada bloque se cifra solo. Bloques iguales -> cifrados iguales (se ven los contornos).
         Relleno PKCS#5. Sin IV.
    CBC: C_i = E_k(P_i XOR C_{i-1}),  C_0 = IV
         Cada bloque depende de todos los anteriores. Relleno PKCS#5. IV de 16 bytes.
    CFB: C_i = P_i XOR E_k(C_{i-1}),  C_0 = IV
         Convierte AES en un cifrador de flujo: SIN relleno, el cifrado mide lo mismo
         que los datos. IV de 16 bytes.

  El IV lo genera CifradoImagenFunctions (aleatorio) y se guarda en imagenes_cifradas.
*/

package cripto.functions.algorithms;

import java.security.GeneralSecurityException;
import java.util.Base64;
import java.util.EnumSet;
import java.util.Set;
import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

public class AES implements Cifrador
{
  /** Llave fija AES-256 (32 bytes). */
  public static final String LLAVE_BASE64 = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

  private static final SecretKeySpec LLAVE = new SecretKeySpec(Base64.getDecoder().decode(LLAVE_BASE64), "AES");
  private static final Set<Modo> MODOS = EnumSet.of(Modo.ECB, Modo.CBC, Modo.CFB);

  @Override
  public String nombre()
  {
    return "AES";
  }

  @Override
  public int tamanoBloque()
  {
    return 16;
  }

  @Override
  public Set<Modo> modosSoportados()
  {
    return MODOS;
  }

  @Override
  public byte[] cifrar(byte[] datos, Modo modo, byte[] iv) throws GeneralSecurityException
  {
    return crear(Cipher.ENCRYPT_MODE, modo, iv).doFinal(datos);
  }

  @Override
  public byte[] descifrar(byte[] datos, Modo modo, byte[] iv) throws GeneralSecurityException
  {
    return crear(Cipher.DECRYPT_MODE, modo, iv).doFinal(datos);
  }

  private Cipher crear(int operacion, Modo modo, byte[] iv) throws GeneralSecurityException
  {
    Cipher cipher = Cipher.getInstance(transformacion(modo));

    if (modo.usaIV)
      cipher.init(operacion, LLAVE, new IvParameterSpec(iv));
    else
      cipher.init(operacion, LLAVE);

    return cipher;
  }

  /** Algoritmo/modo/relleno para javax.crypto.Cipher. */
  private static String transformacion(Modo modo)
  {
    return switch (modo)
    {
      case ECB -> "AES/ECB/PKCS5Padding";
      case CBC -> "AES/CBC/PKCS5Padding";
      case CFB -> "AES/CFB/NoPadding";      // CFB de 128 bits, no necesita relleno
    };
  }
}
