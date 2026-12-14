/*
  ManejadorErrores.java
  Convierte cualquier excepción no atrapada en {"mensaje": "..."}.
  Así los controllers pueden simplemente lanzar excepciones:
    - IllegalArgumentException -> 400 (datos inválidos del cliente)
    - NoSuchElementException   -> 404 (no existe la imagen / imagen cifrada)
    - WebApplicationException  -> el status que traiga (404, 405, ...)
    - cualquier otra           -> 500
*/

package cripto.shared;

import java.util.NoSuchElementException;
import javax.ws.rs.WebApplicationException;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.ExceptionMapper;
import javax.ws.rs.ext.Provider;

@Provider
public class ManejadorErrores implements ExceptionMapper<Throwable>
{
  @Override
  public Response toResponse(Throwable e)
  {
    if (e instanceof WebApplicationException wae)
      return Respuestas.error(wae.getResponse().getStatus(), e.getMessage());

    if (e instanceof IllegalArgumentException)
      return Respuestas.error(400, e.getMessage());

    if (e instanceof NoSuchElementException)
      return Respuestas.error(404, e.getMessage());

    e.printStackTrace();
    return Respuestas.error(500, e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName());
  }
}
