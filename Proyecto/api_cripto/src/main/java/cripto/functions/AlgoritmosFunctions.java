/*
  AlgoritmosFunctions.java
  Catálogo de algoritmos, modos y tamaños de llave para que el frontend
  arme sus selectores sin valores fijos.
*/

package cripto.functions;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import cripto.functions.cifrado.Algoritmo;
import cripto.functions.cifrado.Hill;
import cripto.functions.cifrado.Modo;
import cripto.functions.cifrado.Rsa;

public final class AlgoritmosFunctions
{
  private AlgoritmosFunctions() {}

  public static Map<String, Object> catalogo()
  {
    List<Map<String, Object>> algoritmos = new ArrayList<>();
    for (Algoritmo a : Algoritmo.values())
    {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("algoritmo", a.name());
      m.put("tipo", a.tipo);
      m.put("modos", a.usaModos ? List.of("ECB", "CBC", "CFB") : List.of());
      switch (a)
      {
        case HILL ->
        {
          m.put("tamanoBloque", "n bytes (matriz n×n)");
          m.put("tamanos", rango(Hill.N_MIN, 8));
          m.put("tamanoDefault", 3);
          m.put("unidadTamano", "n");
          m.put("formatoLlave", "Matriz n×n con valores 0-255 y determinante impar: \"3 2 7; 1 5 9; 4 6 11\" o \"[[3,2,7],[1,5,9],[4,6,11]]\"");
        }
        case DES ->
        {
          m.put("tamanoBloque", 8);
          m.put("tamanos", List.of(64));
          m.put("tamanoDefault", 64);
          m.put("unidadTamano", "bits");
          m.put("formatoLlave", "16 dígitos hexadecimales (8 bytes)");
        }
        case AES ->
        {
          m.put("tamanoBloque", 16);
          m.put("tamanos", List.of(128, 192, 256));
          m.put("tamanoDefault", 128);
          m.put("unidadTamano", "bits");
          m.put("formatoLlave", "32, 48 o 64 dígitos hexadecimales (16, 24 o 32 bytes)");
        }
        case RSA ->
        {
          m.put("tamanoBloque", "k-1 bytes de texto plano -> k bytes cifrados (k = bytes de n)");
          m.put("tamanos", List.of(Rsa.BITS_MIN, 1024, 2048));
          m.put("tamanoDefault", 1024);
          m.put("unidadTamano", "bits");
          m.put("formatoLlave", "Pública pub:<n hex>:<e hex> para cifrar; privada priv:<n hex>:<d hex>[:<p hex>:<q hex>] para descifrar");
        }
      }
      algoritmos.add(m);
    }
    List<Map<String, String>> modos = new ArrayList<>();
    for (Modo m : Modo.values())
      modos.add(Map.of("modo", m.name(), "descripcion", m.descripcion, "usaIv", String.valueOf(m.usaIv())));

    Map<String, Object> r = new LinkedHashMap<>();
    r.put("algoritmos", algoritmos);
    r.put("modos", modos);
    r.put("contenidos", List.of(
        Map.of("contenido", CifradoFunctions.PIXELES, "descripcion", "Cifra los bytes RGB de cada píxel. La imagen cifrada se puede ver."),
        Map.of("contenido", CifradoFunctions.ARCHIVO, "descripcion", "Cifra el archivo completo. La recuperada es idéntica byte a byte.")));
    r.put("formatosImagen", List.of("bmp", "png", "jpg", "jpeg"));
    return r;
  }

  private static List<Integer> rango(int a, int b)
  {
    List<Integer> l = new ArrayList<>();
    for (int i = a; i <= b; i++)
      l.add(i);
    return l;
  }
}
