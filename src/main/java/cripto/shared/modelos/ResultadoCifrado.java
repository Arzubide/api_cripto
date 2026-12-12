/*
  ResultadoCifrado.java
  Respuesta de /{algoritmo}/cifrar
*/

package cripto.shared.modelos;

public class ResultadoCifrado
{
  public int id_cifrada;           // usar en /descifrar
  public int id_imagen;            // imagen original guardada en "imagenes"
  public String algoritmo;
  public String modo;
  public String iv;               // Base64 (null en ECB)
  public InfoImagen imagen_original;
  public long tamano_cifrado;      // bytes cifrados (incluye relleno PKCS#5)
  public String datos_cifrados;    // Base64 de los bytes cifrados (exportación)
  public String imagen_cifrada;    // Base64 de un PNG para VER los píxeles cifrados
}
