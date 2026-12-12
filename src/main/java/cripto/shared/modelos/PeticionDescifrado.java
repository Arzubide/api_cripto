/*
  PeticionDescifrado.java
  Cuerpo JSON para descifrar una imagen guardada en imagenes_cifradas.
  {
    "id_cifrada": 1
  }
  El modo y el IV se toman de la BD; la llave es fija.
*/

package cripto.shared.modelos;

public class PeticionDescifrado
{
  public Integer id_cifrada;
}
