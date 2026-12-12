/*
  AESRoute.java
  POST http://localhost:3001/cripto/api/aes/cifrar?modo=ECB
  POST http://localhost:3001/cripto/api/aes/descifrar

  Al descifrar solo se envía el id_cifrada: el modo y el IV se toman del registro guardado
  en imagenes_cifradas y la llave es fija (AES.LLAVE_BASE64).
  Descifrar es POST (y no GET) porque crea un registro nuevo: guarda la imagen recuperada en la BD.
*/

package cripto.routes;

import javax.ws.rs.Consumes;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.controllers.AESController;
import cripto.shared.modelos.PeticionCifrado;
import cripto.shared.modelos.PeticionDescifrado;

@Path("aes")
public class AESRoute
{
  private final AESController controller = new AESController();

  @POST
  @Path("cifrar")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response cifrar(@QueryParam("modo") String modo, PeticionCifrado peticion) throws Exception
  {
    return controller.cifrar(modo, peticion);
  }

  @POST
  @Path("descifrar")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response descifrar(PeticionDescifrado peticion) throws Exception
  {
    return controller.descifrar(peticion);
  }
}
