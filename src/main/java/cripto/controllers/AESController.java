/*
  AESController.java
  Valida la petición y usa el flujo común de imágenes con el algoritmo AES.
*/

package cripto.controllers;

import javax.ws.rs.core.Response;

import cripto.functions.CifradoImagenFunctions;
import cripto.functions.algorithms.AES;
import cripto.functions.algorithms.Cifrador;
import cripto.functions.algorithms.Modo;
import cripto.shared.Respuestas;
import cripto.shared.modelos.PeticionCifrado;
import cripto.shared.modelos.PeticionDescifrado;

public class AESController
{
  private static final Cifrador AES = new AES();

  public Response cifrar(String modo, PeticionCifrado peticion) throws Exception
  {
    if (peticion == null || peticion.imagen == null || peticion.imagen.isBlank())
      throw new IllegalArgumentException("Se debe enviar la imagen en Base64 en el campo \"imagen\"");

    return Respuestas.ok(CifradoImagenFunctions.cifrar(AES, Modo.desde(modo), peticion.nombre, peticion.imagen));
  }

  public Response descifrar(PeticionDescifrado peticion) throws Exception
  {
    if (peticion == null || peticion.id_cifrada == null)
      throw new IllegalArgumentException("Se debe enviar \"id_cifrada\"");

    return Respuestas.ok(CifradoImagenFunctions.descifrar(AES, peticion.id_cifrada));
  }
}
