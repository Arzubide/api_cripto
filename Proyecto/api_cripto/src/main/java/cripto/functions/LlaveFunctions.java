/*
  LlaveFunctions.java
  Generación, lectura y validación de llaves para Hill, DES, AES y RSA.

  Formatos de llave (siempre texto, para que viajen fácil en JSON):
    AES   hexadecimal de 16, 24 o 32 bytes (128/192/256 bits)
    DES   hexadecimal de 8 bytes (64 bits, 56 efectivos + 8 de paridad)
    HILL  matriz n×n con valores 0-255: filas separadas por ';' y valores por espacio o coma
          ("3 2 7; 1 5 9; 4 6 11") o como JSON ("[[3,2,7],[1,5,9],[4,6,11]]")
    RSA   pública  "pub:<n hex>:<e hex>"
          privada  "priv:<n hex>:<d hex>"  o  "priv:<n hex>:<d hex>:<p hex>:<q hex>"
*/

package cripto.functions;

import java.math.BigInteger;
import java.security.InvalidKeyException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.crypto.spec.DESKeySpec;

import com.fasterxml.jackson.core.JsonProcessingException;

import cripto.functions.cifrado.Algoritmo;
import cripto.functions.cifrado.BloqueJce;
import cripto.functions.cifrado.CifradorBloque;
import cripto.functions.cifrado.Hill;
import cripto.functions.cifrado.Rsa;
import cripto.shared.JsonConfig;

public final class LlaveFunctions
{
  private static final SecureRandom RANDOM = new SecureRandom();

  private LlaveFunctions() {}

  // ------------------------------------------------------------------ generar

  /**
   * @param tamano AES: 128/192/256 bits (default 128). DES: se ignora.
   *               HILL: n de la matriz n×n (default 3). RSA: bits del módulo (default 1024).
   */
  public static Map<String, Object> generar(Algoritmo algoritmo, Integer tamano)
  {
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("algoritmo", algoritmo.name());
    switch (algoritmo)
    {
      case AES ->
      {
        int bits = tamano == null ? 128 : tamano;
        if (bits != 128 && bits != 192 && bits != 256)
          throw new IllegalArgumentException("AES acepta llaves de 128, 192 o 256 bits");
        byte[] llave = aleatorio(bits / 8);
        r.put("tamanoBits", bits);
        r.put("llave", Hex.de(llave));
        r.put("iv", Hex.de(aleatorio(16)));
      }
      case DES ->
      {
        byte[] llave;
        do
        {
          llave = aleatorio(8);
          ajustarParidad(llave);
        }
        while (esDebilDes(llave));
        r.put("tamanoBits", 64);
        r.put("bitsEfectivos", 56);
        r.put("llave", Hex.de(llave));
        r.put("iv", Hex.de(aleatorio(8)));
      }
      case HILL ->
      {
        int n = tamano == null ? 3 : tamano;
        int[][] m = Hill.matrizAleatoria(n, RANDOM);
        Hill hill = new Hill(m);
        r.put("n", n);
        r.put("llave", matrizATexto(m));
        r.put("matriz", m);
        r.put("inversa", hill.inversa());
        r.put("determinanteMod256", Hill.determinanteMod256(m));
        r.put("iv", Hex.de(aleatorio(n)));
      }
      case RSA ->
      {
        int bits = tamano == null ? 1024 : tamano;
        Rsa.ParLlaves par = Rsa.generar(bits, RANDOM);
        Rsa.LlavePrivada priv = par.privada();
        r.put("tamanoBits", bits);
        r.put("llavePublica", "pub:" + priv.n().toString(16) + ":" + par.publica().e().toString(16));
        r.put("llavePrivada", "priv:" + priv.n().toString(16) + ":" + priv.d().toString(16) + ":"
                              + priv.p().toString(16) + ":" + priv.q().toString(16));
        r.put("n", priv.n().toString(16));
        r.put("e", par.publica().e().toString(16));
        r.put("d", priv.d().toString(16));
        r.put("p", priv.p().toString(16));
        r.put("q", priv.q().toString(16));
        r.put("nota", "Valores en hexadecimal. Cifra con llavePublica y descifra con llavePrivada.");
      }
    }
    return r;
  }

  /** IV aleatorio del tamaño de bloque del algoritmo/llave. */
  public static byte[] ivAleatorio(int tamanoBloque)
  {
    return aleatorio(tamanoBloque);
  }

  // ------------------------------------------------------------------ validar

  /**
   * Revisa la llave y regresa sus propiedades. Nunca lanza excepción por una llave mala:
   * regresa {"valida": false, "mensaje": "..."}.
   * @param uso "cifrar" o "descifrar" (solo importa para RSA)
   */
  public static Map<String, Object> validar(Algoritmo algoritmo, String llave, String uso)
  {
    Map<String, Object> r = new LinkedHashMap<>();
    r.put("algoritmo", algoritmo.name());
    List<String> advertencias = new ArrayList<>();
    try
    {
      switch (algoritmo)
      {
        case AES, DES ->
        {
          byte[] k = llaveSimetrica(algoritmo, llave);
          r.put("tamanoBits", k.length * 8);
          r.put("tamanoBloque", algoritmo == Algoritmo.AES ? 16 : 8);
          if (algoritmo == Algoritmo.DES)
          {
            r.put("bitsEfectivos", 56);
            if (!paridadCorrecta(k))
              advertencias.add("Los bits de paridad no son impares. DES los ignora, así que la llave funciona igual.");
          }
        }
        case HILL ->
        {
          int[][] m = matrizHill(llave);
          Hill hill = new Hill(m); // lanza si no es invertible
          r.put("n", m.length);
          r.put("tamanoBloque", m.length);
          r.put("matriz", m);
          r.put("determinanteMod256", Hill.determinanteMod256(m));
          r.put("inversa", hill.inversa());
          if (m.length != 3)
            advertencias.add("Con n = 3 cada bloque es exactamente un píxel RGB.");
        }
        case RSA ->
        {
          boolean descifrar = "descifrar".equalsIgnoreCase(uso) || (llave != null && llave.trim().startsWith("priv:"));
          if (descifrar)
          {
            Rsa.LlavePrivada k = rsaPrivada(llave);
            r.put("tipo", "privada");
            r.put("tamanoBits", k.n().bitLength());
            r.put("usaTCR", k.p() != null);
            if (k.p() == null)
              advertencias.add("Sin p y q el descifrado no puede usar el Teorema Chino del Residuo y es más lento.");
          }
          else
          {
            Rsa.LlavePublica k = rsaPublica(llave);
            r.put("tipo", "publica");
            r.put("tamanoBits", k.n().bitLength());
            r.put("e", k.e().toString(16));
          }
        }
      }
      r.put("valida", true);
      r.put("mensaje", "Llave válida");
    }
    catch (IllegalArgumentException e)
    {
      r.put("valida", false);
      r.put("mensaje", e.getMessage());
    }
    r.put("advertencias", advertencias);
    return r;
  }

  // ------------------------------------------------------------------ lectura

  /** Construye el cifrador de bloque (Hill, DES o AES) a partir del texto de la llave. */
  public static CifradorBloque cifradorBloque(Algoritmo algoritmo, String llave)
  {
    return switch (algoritmo)
    {
      case HILL -> new Hill(matrizHill(llave));
      case AES, DES -> new BloqueJce(algoritmo.name(), llaveSimetrica(algoritmo, llave));
      case RSA -> throw new IllegalArgumentException("RSA no es un cifrador de bloque con modos de operación");
    };
  }

  public static byte[] llaveSimetrica(Algoritmo algoritmo, String llave)
  {
    byte[] k = Hex.aBytes(llave, "la llave " + algoritmo);
    if (algoritmo == Algoritmo.AES && k.length != 16 && k.length != 24 && k.length != 32)
      throw new IllegalArgumentException("La llave AES debe medir 16, 24 o 32 bytes (32, 48 o 64 dígitos hex); mide " + k.length + " bytes");
    if (algoritmo == Algoritmo.DES)
    {
      if (k.length != 8)
        throw new IllegalArgumentException("La llave DES debe medir 8 bytes (16 dígitos hex); mide " + k.length + " bytes");
      if (esDebilDes(k))
        throw new IllegalArgumentException("Es una llave débil o semidébil de DES: cifrar dos veces regresa el texto original");
    }
    return k;
  }

  public static int[][] matrizHill(String llave)
  {
    if (llave == null || llave.isBlank())
      throw new IllegalArgumentException("Falta la matriz de Hill");
    String t = llave.trim();
    int[][] m;
    if (t.startsWith("["))
    {
      try
      {
        m = JsonConfig.MAPPER.readValue(t, int[][].class);
      }
      catch (JsonProcessingException e)
      {
        throw new IllegalArgumentException("La matriz de Hill en JSON no es válida: usa [[a,b],[c,d]]");
      }
    }
    else
    {
      String[] filas = t.split(";");
      m = new int[filas.length][];
      for (int i = 0; i < filas.length; i++)
      {
        String[] vals = filas[i].trim().split("[\\s,]+");
        m[i] = new int[vals.length];
        for (int j = 0; j < vals.length; j++)
        {
          try
          {
            m[i][j] = Integer.parseInt(vals[j]);
          }
          catch (NumberFormatException e)
          {
            throw new IllegalArgumentException("Valor no numérico en la matriz de Hill: '" + vals[j] + "'");
          }
        }
      }
    }
    return m;
  }

  public static String matrizATexto(int[][] m)
  {
    StringBuilder sb = new StringBuilder();
    for (int i = 0; i < m.length; i++)
    {
      if (i > 0)
        sb.append("; ");
      for (int j = 0; j < m[i].length; j++)
      {
        if (j > 0)
          sb.append(' ');
        sb.append(m[i][j]);
      }
    }
    return sb.toString();
  }

  public static Rsa.LlavePublica rsaPublica(String llave)
  {
    String[] p = partesRsa(llave);
    if (!p[0].equals("pub"))
      throw new IllegalArgumentException("Para cifrar con RSA usa la llave pública (pub:<n>:<e>)");
    if (p.length != 3)
      throw new IllegalArgumentException("La llave pública RSA debe tener el formato pub:<n hex>:<e hex>");
    BigInteger n = bigHex(p[1], "n"), e = bigHex(p[2], "e");
    validarModulo(n);
    if (e.compareTo(BigInteger.ONE) <= 0 || e.compareTo(n) >= 0 || !e.testBit(0))
      throw new IllegalArgumentException("El exponente público e debe ser impar y estar entre 1 y n");
    return new Rsa.LlavePublica(n, e);
  }

  public static Rsa.LlavePrivada rsaPrivada(String llave)
  {
    String[] p = partesRsa(llave);
    if (!p[0].equals("priv"))
      throw new IllegalArgumentException("Para descifrar con RSA usa la llave privada (priv:<n>:<d>[:<p>:<q>])");
    if (p.length != 3 && p.length != 5)
      throw new IllegalArgumentException("La llave privada RSA debe tener el formato priv:<n hex>:<d hex> o priv:<n>:<d>:<p>:<q>");
    BigInteger n = bigHex(p[1], "n"), d = bigHex(p[2], "d");
    validarModulo(n);
    if (d.signum() <= 0 || d.compareTo(n) >= 0)
      throw new IllegalArgumentException("El exponente privado d debe estar entre 1 y n");
    BigInteger pp = null, qq = null;
    if (p.length == 5)
    {
      pp = bigHex(p[3], "p");
      qq = bigHex(p[4], "q");
      if (!pp.multiply(qq).equals(n))
        throw new IllegalArgumentException("p · q no es igual a n");
      if (!pp.isProbablePrime(40) || !qq.isProbablePrime(40))
        throw new IllegalArgumentException("p y q deben ser primos");
      BigInteger phi = pp.subtract(BigInteger.ONE).multiply(qq.subtract(BigInteger.ONE));
      if (!d.gcd(phi).equals(BigInteger.ONE))
        throw new IllegalArgumentException("d no es invertible módulo φ(n)");
    }
    return new Rsa.LlavePrivada(n, d, pp, qq);
  }

  /** Comprueba que una pública y una privada forman un par: (m^e)^d ≡ m (mod n). */
  public static boolean esParRsa(Rsa.LlavePublica pub, Rsa.LlavePrivada priv)
  {
    if (!pub.n().equals(priv.n()))
      return false;
    BigInteger m = new BigInteger(pub.n().bitLength() - 1, RANDOM);
    return m.modPow(pub.e(), pub.n()).modPow(priv.d(), pub.n()).equals(m);
  }

  // ------------------------------------------------------------------ auxiliares

  private static String[] partesRsa(String llave)
  {
    if (llave == null || llave.isBlank())
      throw new IllegalArgumentException("Falta la llave RSA");
    return llave.trim().replaceAll("\\s", "").toLowerCase().split(":");
  }

  private static BigInteger bigHex(String s, String nombre)
  {
    try
    {
      return new BigInteger(s, 16);
    }
    catch (NumberFormatException e)
    {
      throw new IllegalArgumentException("El valor " + nombre + " de la llave RSA no es hexadecimal");
    }
  }

  private static void validarModulo(BigInteger n)
  {
    if (n.bitLength() < Rsa.BITS_MIN || n.bitLength() > Rsa.BITS_MAX)
      throw new IllegalArgumentException("El módulo n debe medir entre " + Rsa.BITS_MIN + " y " + Rsa.BITS_MAX + " bits; mide " + n.bitLength());
  }

  private static byte[] aleatorio(int n)
  {
    byte[] b = new byte[n];
    RANDOM.nextBytes(b);
    return b;
  }

  private static boolean esDebilDes(byte[] k)
  {
    byte[] conParidad = k.clone();
    ajustarParidad(conParidad); // DES ignora el bit de paridad
    try
    {
      return DESKeySpec.isWeak(conParidad, 0) || esSemiDebilDes(conParidad);
    }
    catch (InvalidKeyException e)
    {
      return true;
    }
  }

  private static final String[] SEMIDEBILES =
  {
    "01fe01fe01fe01fe", "fe01fe01fe01fe01", "1fe01fe00ef10ef1", "e01fe01ff10ef10e",
    "01e001e001f101f1", "e001e001f101f101", "1ffe1ffe0efe0efe", "fe1ffe1ffe0efe0e",
    "011f011f010e010e", "1f011f010e010e01", "e0fee0fef1fef1fe", "fee0fee0fef1fef1"
  };

  private static boolean esSemiDebilDes(byte[] k)
  {
    String h = Hex.de(k);
    for (String s : SEMIDEBILES)
      if (s.equals(h))
        return true;
    return false;
  }

  /** Cada byte de una llave DES debe tener un número impar de unos. */
  private static void ajustarParidad(byte[] k)
  {
    for (int i = 0; i < k.length; i++)
    {
      int b = k[i] & 0xFE;
      k[i] = (byte) (Integer.bitCount(b) % 2 == 0 ? b | 1 : b);
    }
  }

  private static boolean paridadCorrecta(byte[] k)
  {
    for (byte b : k)
      if (Integer.bitCount(b & 0xFF) % 2 == 0)
        return false;
    return true;
  }
}
