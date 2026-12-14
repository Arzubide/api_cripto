/*
  Hill.java
  Cifrado de Hill sobre bytes (aritmética módulo 256).
    C = K · P (mod 256)        P = K^-1 · C (mod 256)
  P y C son vectores columna de n bytes (un bloque) y K es una matriz n×n.
  K es invertible módulo 256  <=>  det(K) es impar (unidad en Z_256).
  Con n = 3 cada bloque es exactamente un píxel (R, G, B).
*/

package cripto.functions.cifrado;

import java.math.BigInteger;
import java.security.SecureRandom;

public class Hill implements CifradorBloque
{
  public static final int N_MIN = 2;
  public static final int N_MAX = 16;

  private final int n;
  private final int[][] k;
  private final int[][] kInv;

  public Hill(int[][] llave)
  {
    if (llave == null || llave.length < N_MIN || llave.length > N_MAX)
      throw new IllegalArgumentException("La matriz de Hill debe ser de " + N_MIN + "x" + N_MIN + " a " + N_MAX + "x" + N_MAX);
    this.n = llave.length;
    this.k = new int[n][n];
    for (int i = 0; i < n; i++)
    {
      if (llave[i].length != n)
        throw new IllegalArgumentException("La matriz de Hill debe ser cuadrada (" + n + "x" + n + ")");
      for (int j = 0; j < n; j++)
      {
        if (llave[i][j] < 0 || llave[i][j] > 255)
          throw new IllegalArgumentException("Los valores de la matriz de Hill deben estar entre 0 y 255");
        k[i][j] = llave[i][j];
      }
    }
    this.kInv = inversaMod256(k);
    if (kInv == null)
      throw new IllegalArgumentException("La matriz no es invertible módulo 256: su determinante es par (det mod 256 = "
                                         + determinanteMod256(k) + ")");
  }

  /** Genera una matriz n×n aleatoria e invertible módulo 256. */
  public static int[][] matrizAleatoria(int n, SecureRandom rnd)
  {
    if (n < N_MIN || n > N_MAX)
      throw new IllegalArgumentException("El tamaño de la matriz de Hill debe estar entre " + N_MIN + " y " + N_MAX);
    while (true)
    {
      int[][] m = new int[n][n];
      for (int i = 0; i < n; i++)
        for (int j = 0; j < n; j++)
          m[i][j] = rnd.nextInt(256);
      if (inversaMod256(m) != null)
        return m;
    }
  }

  /**
   * Inversa módulo 256 por Gauss-Jordan. En Z_256 las unidades son los impares,
   * así que cada pivote debe ser impar. Devuelve null si no es invertible.
   */
  public static int[][] inversaMod256(int[][] m)
  {
    int n = m.length;
    int[][] a = new int[n][2 * n];
    for (int i = 0; i < n; i++)
    {
      for (int j = 0; j < n; j++)
        a[i][j] = Math.floorMod(m[i][j], 256);
      a[i][n + i] = 1;
    }
    for (int col = 0; col < n; col++)
    {
      int piv = -1;
      for (int r = col; r < n; r++)
        if ((a[r][col] & 1) == 1) { piv = r; break; }
      if (piv < 0)
        return null; // det par -> no invertible
      int[] tmp = a[col]; a[col] = a[piv]; a[piv] = tmp;
      int inv = inversoMod256(a[col][col]);
      for (int j = 0; j < 2 * n; j++)
        a[col][j] = (a[col][j] * inv) & 0xFF;
      for (int r = 0; r < n; r++)
      {
        if (r == col || a[r][col] == 0)
          continue;
        int f = a[r][col];
        for (int j = 0; j < 2 * n; j++)
          a[r][j] = (a[r][j] - f * a[col][j]) & 0xFF;
      }
    }
    int[][] inv = new int[n][n];
    for (int i = 0; i < n; i++)
      System.arraycopy(a[i], n, inv[i], 0, n);
    return inv;
  }

  /** Determinante exacto (algoritmo de Bareiss, solo enteros) reducido módulo 256. */
  public static int determinanteMod256(int[][] m)
  {
    int n = m.length;
    BigInteger[][] a = new BigInteger[n][n];
    for (int i = 0; i < n; i++)
      for (int j = 0; j < n; j++)
        a[i][j] = BigInteger.valueOf(m[i][j]);
    BigInteger prev = BigInteger.ONE;
    int signo = 1;
    for (int k = 0; k < n - 1; k++)
    {
      if (a[k][k].signum() == 0)
      {
        int s = -1;
        for (int r = k + 1; r < n; r++)
          if (a[r][k].signum() != 0) { s = r; break; }
        if (s < 0)
          return 0;
        BigInteger[] t = a[k]; a[k] = a[s]; a[s] = t;
        signo = -signo;
      }
      for (int i = k + 1; i < n; i++)
        for (int j = k + 1; j < n; j++)
          a[i][j] = a[i][j].multiply(a[k][k]).subtract(a[i][k].multiply(a[k][j])).divide(prev);
      prev = a[k][k];
    }
    BigInteger det = a[n - 1][n - 1];
    if (signo < 0)
      det = det.negate();
    return det.mod(BigInteger.valueOf(256)).intValue();
  }

  /** Inverso multiplicativo de un impar módulo 256. */
  static int inversoMod256(int x)
  {
    x &= 0xFF;
    for (int y = 1; y < 256; y += 2)
      if (((x * y) & 0xFF) == 1)
        return y;
    throw new ArithmeticException(x + " no tiene inverso módulo 256");
  }

  private static void multiplicar(int[][] mat, byte[] in, int inOff, byte[] out, int outOff, int n)
  {
    int[] v = new int[n];
    for (int i = 0; i < n; i++)
      v[i] = in[inOff + i] & 0xFF;
    for (int i = 0; i < n; i++)
    {
      int s = 0;
      for (int j = 0; j < n; j++)
        s += mat[i][j] * v[j];
      out[outOff + i] = (byte) s; // (byte) == mod 256
    }
  }

  @Override
  public int tamanoBloque()
  {
    return n;
  }

  @Override
  public void cifrarBloque(byte[] in, int inOff, byte[] out, int outOff)
  {
    multiplicar(k, in, inOff, out, outOff, n);
  }

  @Override
  public void descifrarBloque(byte[] in, int inOff, byte[] out, int outOff)
  {
    multiplicar(kInv, in, inOff, out, outOff, n);
  }

  public int[][] matriz()
  {
    return k;
  }

  public int[][] inversa()
  {
    return kInv;
  }
}
