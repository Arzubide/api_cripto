/*
  ModosOperacion.java
  Implementación manual de los modos ECB, CBC y CFB sobre cualquier CifradorBloque.
    - ECB y CBC usan relleno PKCS#7.
    - CFB usa segmento = tamaño de bloque y no necesita relleno
      (el último bloque parcial solo se trunca).
*/

package cripto.functions.cifrado;

import java.util.Arrays;

public final class ModosOperacion
{
  private ModosOperacion() {}

  public static byte[] cifrar(CifradorBloque c, Modo modo, byte[] iv, byte[] plano)
  {
    int bs = c.tamanoBloque();
    return switch (modo)
    {
      case ECB ->
      {
        byte[] p = rellenar(plano, bs);
        byte[] out = new byte[p.length];
        for (int i = 0; i < p.length; i += bs)
          c.cifrarBloque(p, i, out, i);
        yield out;
      }
      case CBC ->
      {
        byte[] p = rellenar(plano, bs);
        byte[] out = new byte[p.length];
        byte[] anterior = iv.clone();
        byte[] x = new byte[bs];
        for (int i = 0; i < p.length; i += bs)
        {
          for (int j = 0; j < bs; j++)
            x[j] = (byte) (p[i + j] ^ anterior[j]);
          c.cifrarBloque(x, 0, out, i);
          System.arraycopy(out, i, anterior, 0, bs);
        }
        yield out;
      }
      case CFB -> cfb(c, iv, plano, true);
    };
  }

  public static byte[] descifrar(CifradorBloque c, Modo modo, byte[] iv, byte[] cifrado)
  {
    int bs = c.tamanoBloque();
    return switch (modo)
    {
      case ECB ->
      {
        validarMultiplo(cifrado, bs);
        byte[] out = new byte[cifrado.length];
        for (int i = 0; i < cifrado.length; i += bs)
          c.descifrarBloque(cifrado, i, out, i);
        yield quitarRelleno(out, bs);
      }
      case CBC ->
      {
        validarMultiplo(cifrado, bs);
        byte[] out = new byte[cifrado.length];
        byte[] anterior = iv.clone();
        for (int i = 0; i < cifrado.length; i += bs)
        {
          c.descifrarBloque(cifrado, i, out, i);
          for (int j = 0; j < bs; j++)
            out[i + j] ^= anterior[j];
          System.arraycopy(cifrado, i, anterior, 0, bs);
        }
        yield quitarRelleno(out, bs);
      }
      // En CFB el descifrado también usa la función de CIFRADO del bloque.
      case CFB -> cfb(c, iv, cifrado, false);
    };
  }

  private static byte[] cfb(CifradorBloque c, byte[] iv, byte[] entrada, boolean cifrando)
  {
    int bs = c.tamanoBloque();
    byte[] out = new byte[entrada.length];
    byte[] registro = iv.clone();
    byte[] flujo = new byte[bs];
    for (int i = 0; i < entrada.length; i += bs)
    {
      c.cifrarBloque(registro, 0, flujo, 0);
      int len = Math.min(bs, entrada.length - i);
      for (int j = 0; j < len; j++)
        out[i + j] = (byte) (entrada[i + j] ^ flujo[j]);
      if (len == bs) // el registro se alimenta con el bloque CIFRADO
        System.arraycopy(cifrando ? out : entrada, i, registro, 0, bs);
    }
    return out;
  }

  private static void validarMultiplo(byte[] datos, int bs)
  {
    if (datos.length == 0 || datos.length % bs != 0)
      throw new IllegalArgumentException("Los datos cifrados no son múltiplo del tamaño de bloque (" + bs + " bytes)");
  }

  static byte[] rellenar(byte[] datos, int bs)
  {
    int n = bs - (datos.length % bs);
    byte[] out = Arrays.copyOf(datos, datos.length + n);
    Arrays.fill(out, datos.length, out.length, (byte) n);
    return out;
  }

  static byte[] quitarRelleno(byte[] datos, int bs)
  {
    int n = datos[datos.length - 1] & 0xFF;
    if (n < 1 || n > bs)
      throw new IllegalArgumentException("Relleno PKCS#7 inválido: la llave o el IV son incorrectos");
    for (int i = datos.length - n; i < datos.length; i++)
      if ((datos[i] & 0xFF) != n)
        throw new IllegalArgumentException("Relleno PKCS#7 inválido: la llave o el IV son incorrectos");
    return Arrays.copyOf(datos, datos.length - n);
  }
}
