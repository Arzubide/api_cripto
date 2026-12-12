/*
  PeticionCifrado.java
  Cuerpo JSON para cifrar una imagen (igual para AES, DES, Hill...).
  {
    "nombre": "gato.png",          (opcional)
    "imagen": "iVBORw0KGgo..."     (Base64 del archivo BMP/PNG/JPG/JPEG)
  }
  La llave es fija (definida en cada algoritmo), no se envía.
*/

package cripto.shared.modelos;

public class PeticionCifrado
{
  public String nombre;
  public String imagen;
}
