/*
  AlgoritmosRoute.java
  GET /cripto/api/algoritmos   catálogo de algoritmos, modos y tamaños de llave
*/

package cripto.routes;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.controllers.AlgoritmosController;

@Path("algoritmos")
public class AlgoritmosRoute
{
  private final AlgoritmosController controller = new AlgoritmosController();

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response catalogo()
  {
    return controller.catalogo();
  }
}
