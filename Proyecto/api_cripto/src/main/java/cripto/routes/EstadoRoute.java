/*
  EstadoRoute.java
  GET http://localhost:8080/cripto/api/estado
  Sirve para comprobar que la API y la base de datos están arriba.
*/

package cripto.routes;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.controllers.EstadoController;

@Path("estado")
public class EstadoRoute
{
  private final EstadoController controller = new EstadoController();

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response estado()
  {
    return controller.estado();
  }
}
