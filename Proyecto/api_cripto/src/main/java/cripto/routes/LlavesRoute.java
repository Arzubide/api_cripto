/*
  LlavesRoute.java
  GET  /cripto/api/llaves/generar?algoritmo=AES&tamano=256
  POST /cripto/api/llaves/validar   {"algoritmo":"AES","llave":"..."}
*/

package cripto.routes;

import javax.ws.rs.Consumes;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.controllers.LlavesController;

@Path("llaves")
public class LlavesRoute
{
  private final LlavesController controller = new LlavesController();

  @GET
  @Path("generar")
  @Produces(MediaType.APPLICATION_JSON)
  public Response generar(@QueryParam("algoritmo") String algoritmo, @QueryParam("tamano") Integer tamano)
  {
    return controller.generar(algoritmo, tamano);
  }

  @POST
  @Path("validar")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response validar(LlavesController.SolicitudValidar solicitud)
  {
    return controller.validar(solicitud);
  }
}
