/*
  ResultadoDescifrado.java
  Respuesta de /{algoritmo}/descifrar
*/

package cripto.shared.modelos;

public class ResultadoDescifrado
{
  public int id_imagen;            // imagen recuperada guardada en "imagenes" (origen DESCIFRADA)
  public int id_cifrada;
  public String algoritmo;
  public String modo;
  public String nombre;
  public String formato;
  public int ancho;
  public int alto;
  public long tamano_bytes;
  public String imagen;            // Base64 del archivo recuperado
}
