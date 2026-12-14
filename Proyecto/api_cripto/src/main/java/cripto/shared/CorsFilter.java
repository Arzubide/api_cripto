/*
  CorsFilter.java
  Permite que el frontend (otro repo, otro puerto en localhost) consuma la API
  desde el navegador. Responde también las peticiones OPTIONS (preflight).
*/

package cripto.shared;

import javax.ws.rs.container.ContainerRequestContext;
import javax.ws.rs.container.ContainerRequestFilter;
import javax.ws.rs.container.ContainerResponseContext;
import javax.ws.rs.container.ContainerResponseFilter;
import javax.ws.rs.container.PreMatching;
import javax.ws.rs.core.MultivaluedMap;
import javax.ws.rs.core.Response;
import javax.ws.rs.ext.Provider;

@Provider
@PreMatching
public class CorsFilter implements ContainerRequestFilter, ContainerResponseFilter
{
  @Override
  public void filter(ContainerRequestContext peticion)
  {
    if ("OPTIONS".equalsIgnoreCase(peticion.getMethod()))
      peticion.abortWith(Response.ok().build());
  }

  @Override
  public void filter(ContainerRequestContext peticion, ContainerResponseContext respuesta)
  {
    MultivaluedMap<String, Object> h = respuesta.getHeaders();
    h.putSingle("Access-Control-Allow-Origin", "*");
    h.putSingle("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
    h.putSingle("Access-Control-Allow-Headers", "Content-Type, Authorization");
    h.putSingle("Access-Control-Expose-Headers", "Content-Disposition");
  }
}
