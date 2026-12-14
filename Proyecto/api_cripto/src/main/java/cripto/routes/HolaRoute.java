/*
  HolaRoute.java
  ROUTE: solo define la URL, el método HTTP y los parámetros.
  No contiene lógica: delega todo al controller.

  GET http://localhost:8080/cripto/api/hola
*/

package cripto.routes;

import javax.ws.rs.GET;
import javax.ws.rs.Path;
import javax.ws.rs.Produces;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.controllers.HolaController;

@Path("hola")
public class HolaRoute
{
  private final HolaController controller = new HolaController();

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response hola()
  {
    return controller.saludar();
  }
}
