/*
  Rsa.java
  RSA implementado con BigInteger (sin javax.crypto) para mostrar las matemáticas:
    Generación:  n = p·q,  φ(n) = (p-1)(q-1),  e = 65537,  d = e^-1 mod φ(n)
    Cifrado:     c = m^e mod n
    Descifrado:  m = c^d mod n   (con el Teorema Chino del Residuo si se conocen p y q)

  Para cifrar una imagen, los bytes se parten en bloques de k-1 bytes
  (k = bytes del módulo n), así cada bloque m cumple m < n. Cada bloque cifrado
  ocupa k bytes. Antes de partir se antepone la longitud original (4 bytes)
  para poder quitar el relleno con ceros al descifrar.

  Es RSA "de libro" (sin OAEP): es determinista, así que bloques iguales
  producen cifrados iguales, igual que ECB. Sirve para el análisis.
*/

package cripto.functions.cifrado;

import java.math.BigInteger;
import java.nio.ByteBuffer;
import java.security.SecureRandom;
import java.util.stream.IntStream;

public final class Rsa
{
  public static final int BITS_MIN = 512;
  public static final int BITS_MAX = 4096;
  public static final BigInteger E_DEFAULT = BigInteger.valueOf(65537);

  private Rsa() {}

  public record LlavePublica(BigInteger n, BigInteger e) {}

  /** p y q pueden ser null; si están, se usa el TCR para descifrar más rápido. */
  public record LlavePrivada(BigInteger n, BigInteger d, BigInteger p, BigInteger q) {}

  public record ParLlaves(LlavePublica publica, LlavePrivada privada) {}

  public static ParLlaves generar(int bits, SecureRandom rnd)
  {
    if (bits < BITS_MIN || bits > BITS_MAX || bits % 8 != 0)
      throw new IllegalArgumentException("El tamaño de RSA debe ser múltiplo de 8 entre " + BITS_MIN + " y " + BITS_MAX + " bits");
    BigInteger e = E_DEFAULT;
    while (true)
    {
      BigInteger p = BigInteger.probablePrime(bits / 2, rnd);
      BigInteger q = BigInteger.probablePrime(bits - bits / 2, rnd);
      if (p.equals(q))
        continue;
      BigInteger n = p.multiply(q);
      if (n.bitLength() != bits)
        continue;
      BigInteger phi = p.subtract(BigInteger.ONE).multiply(q.subtract(BigInteger.ONE));
      if (!e.gcd(phi).equals(BigInteger.ONE))
        continue;
      BigInteger d = e.modInverse(phi);
      return new ParLlaves(new LlavePublica(n, e), new LlavePrivada(n, d, p, q));
    }
  }

  /** Bytes que ocupa el módulo n. */
  public static int k(BigInteger n)
  {
    return (n.bitLength() + 7) / 8;
  }

  public static byte[] cifrar(LlavePublica llave, byte[] plano)
  {
    int k = k(llave.n());
    int bp = k - 1; // bytes de texto plano por bloque
    byte[] conLongitud = ByteBuffer.allocate(4 + plano.length).putInt(plano.length).put(plano).array();
    int bloques = (conLongitud.length + bp - 1) / bp;
    byte[] out = new byte[bloques * k];
    IntStream.range(0, bloques).parallel().forEach(b ->
    {
      int ini = b * bp;
      int len = Math.min(bp, conLongitud.length - ini);
      byte[] bloque = new byte[bp]; // relleno con ceros al final
      System.arraycopy(conLongitud, ini, bloque, 0, len);
      BigInteger m = new BigInteger(1, bloque);
      BigInteger c = m.modPow(llave.e(), llave.n());
      escribir(c, out, b * k, k);
    });
    return out;
  }

  public static byte[] descifrar(LlavePrivada llave, byte[] cifrado)
  {
    int k = k(llave.n());
    int bp = k - 1;
    if (cifrado.length == 0 || cifrado.length % k != 0)
      throw new IllegalArgumentException("Los datos cifrados no son múltiplo del tamaño de bloque RSA (" + k + " bytes): ¿llave equivocada?");
    int bloques = cifrado.length / k;
    byte[] plano = new byte[bloques * bp];

    boolean tcr = llave.p() != null && llave.q() != null;
    BigInteger dp = null, dq = null, qInv = null;
    if (tcr)
    {
      dp = llave.d().mod(llave.p().subtract(BigInteger.ONE));
      dq = llave.d().mod(llave.q().subtract(BigInteger.ONE));
      qInv = llave.q().modInverse(llave.p());
    }
    final BigInteger fdp = dp, fdq = dq, fqInv = qInv;

    IntStream.range(0, bloques).parallel().forEach(b ->
    {
      byte[] bloque = new byte[k];
      System.arraycopy(cifrado, b * k, bloque, 0, k);
      BigInteger c = new BigInteger(1, bloque);
      if (c.compareTo(llave.n()) >= 0)
        throw new IllegalArgumentException("Bloque cifrado mayor que n: la llave no corresponde a estos datos");
      BigInteger m;
      if (tcr)
      {
        BigInteger m1 = c.modPow(fdp, llave.p());
        BigInteger m2 = c.modPow(fdq, llave.q());
        BigInteger h = fqInv.multiply(m1.subtract(m2)).mod(llave.p());
        m = m2.add(h.multiply(llave.q()));
      }
      else
      {
        m = c.modPow(llave.d(), llave.n());
      }
      if (m.bitLength() > bp * 8)
        throw new IllegalArgumentException("La llave privada no corresponde a estos datos");
      escribir(m, plano, b * bp, bp);
    });

    int longitud = ByteBuffer.wrap(plano, 0, 4).getInt();
    if (longitud < 0 || longitud > plano.length - 4)
      throw new IllegalArgumentException("La llave privada no corresponde a estos datos");
    byte[] out = new byte[longitud];
    System.arraycopy(plano, 4, out, 0, longitud);
    return out;
  }

  /** Escribe x como entero sin signo big-endian de exactamente len bytes. */
  private static void escribir(BigInteger x, byte[] out, int off, int len)
  {
    byte[] b = x.toByteArray();
    int ini = b.length > len ? b.length - len : 0; // quita el byte de signo
    int n = b.length - ini;
    System.arraycopy(b, ini, out, off + len - n, n);
  }
}
