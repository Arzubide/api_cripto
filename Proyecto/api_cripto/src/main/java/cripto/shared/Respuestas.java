/*
  Respuestas.java
  Atajos para construir respuestas HTTP en JSON y no repetir
  Response.status(...).entity(...).build() en cada controller.
*/

package cripto.shared;

import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

public final class Respuestas
{
  private Respuestas() {}

  /** 200 con cualquier objeto serializable a JSON. */
  public static Response ok(Object cuerpo)
  {
    return Response.ok(cuerpo, MediaType.APPLICATION_JSON).build();
  }

  /** 200 con {"mensaje": "..."} */
  public static Response mensaje(String mensaje)
  {
    return ok(new Respuesta(mensaje));
  }

  /** Error con el código indicado y {"mensaje": "..."} */
  public static Response error(int status, String mensaje)
  {
    return Response.status(status).type(MediaType.APPLICATION_JSON).entity(new Respuesta(mensaje)).build();
  }

  /**
   * 200 con un archivo binario (imagen, .bin, ...).
   * descargar = true agrega Content-Disposition: attachment para que el navegador lo baje.
   */
  public static Response archivo(byte[] bytes, String tipoMime, String nombre, boolean descargar)
  {
    return Response.ok(bytes, tipoMime)
                   .header("Content-Disposition", (descargar ? "attachment" : "inline") + "; filename=\"" + nombre + "\"")
                   .build();
  }

  /** 400 Bad Request, igual que el código base del profesor. */
  public static Response error(String mensaje)
  {
    return error(400, mensaje);
  }
}
