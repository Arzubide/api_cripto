/*
  EstadoController.java
*/

package cripto.controllers;

import java.util.LinkedHashMap;
import java.util.Map;
import javax.ws.rs.core.Response;

import cripto.functions.EstadoFunctions;
import cripto.shared.Respuestas;

public class EstadoController
{
  public Response estado()
  {
    Map<String, Object> estado = new LinkedHashMap<>();
    estado.put("api", "ok");
    estado.put("java", System.getProperty("java.version"));

    try
    {
      var tablas = EstadoFunctions.tablas();
      estado.put("base_datos", "ok");
      estado.put("tablas", tablas);
      return Respuestas.ok(estado);
    }
    catch (Exception e)
    {
      estado.put("base_datos", "error: " + e.getMessage());
      return Response.status(503).entity(estado).build();
    }
  }
}
