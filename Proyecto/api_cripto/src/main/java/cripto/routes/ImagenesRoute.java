/*
  ImagenesRoute.java
  POST   /cripto/api/imagenes                      subir imagen (multipart/form-data, campo "archivo")
  GET    /cripto/api/imagenes?origen=ORIGINAL       listar
  GET    /cripto/api/imagenes/{id}                  metadatos (dimensiones, bytes, hashes, RGB promedio)
  GET    /cripto/api/imagenes/{id}/archivo          la imagen (?descargar=true para bajarla)
  GET    /cripto/api/imagenes/{id}/rgb              componentes RGB (?x=&y=&ancho=&alto=)
  GET    /cripto/api/imagenes/{id}/rgb.csv          todos los píxeles en CSV
  GET    /cripto/api/imagenes/{id}/comparar/{otra}  SHA-256 de ambas imágenes
  DELETE /cripto/api/imagenes/{id}
*/

package cripto.routes;

import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import javax.ws.rs.Consumes;
import javax.ws.rs.DELETE;
import javax.ws.rs.DefaultValue;
import javax.ws.rs.GET;
import javax.ws.rs.POST;
import javax.ws.rs.Path;
import javax.ws.rs.PathParam;
import javax.ws.rs.Produces;
import javax.ws.rs.QueryParam;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import org.glassfish.jersey.media.multipart.FormDataContentDisposition;
import org.glassfish.jersey.media.multipart.FormDataParam;

import cripto.controllers.ImagenesController;

@Path("imagenes")
public class ImagenesRoute
{
  private final ImagenesController controller = new ImagenesController();

  @POST
  @Consumes(MediaType.MULTIPART_FORM_DATA)
  @Produces(MediaType.APPLICATION_JSON)
  public Response subir(@FormDataParam("archivo") InputStream archivo,
                        @FormDataParam("archivo") FormDataContentDisposition info) throws SQLException, IOException
  {
    return controller.subir(archivo, info == null ? null : info.getFileName());
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response listar(@QueryParam("origen") String origen) throws SQLException
  {
    return controller.listar(origen);
  }

  @GET
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public Response metadatos(@PathParam("id") int id) throws SQLException
  {
    return controller.metadatos(id);
  }

  @GET
  @Path("{id}/archivo")
  public Response archivo(@PathParam("id") int id, @QueryParam("descargar") @DefaultValue("false") boolean descargar) throws SQLException
  {
    return controller.archivo(id, descargar);
  }

  @GET
  @Path("{id}/rgb")
  @Produces(MediaType.APPLICATION_JSON)
  public Response rgb(@PathParam("id") int id,
                      @QueryParam("x") @DefaultValue("0") int x,
                      @QueryParam("y") @DefaultValue("0") int y,
                      @QueryParam("ancho") Integer ancho,
                      @QueryParam("alto") Integer alto) throws SQLException
  {
    return controller.rgb(id, x, y, ancho, alto);
  }

  @GET
  @Path("{id}/rgb.csv")
  public Response rgbCsv(@PathParam("id") int id) throws SQLException
  {
    return controller.rgbCsv(id);
  }

  @GET
  @Path("{id}/comparar/{otra}")
  @Produces(MediaType.APPLICATION_JSON)
  public Response comparar(@PathParam("id") int id, @PathParam("otra") int otra) throws SQLException
  {
    return controller.comparar(id, otra);
  }

  @DELETE
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public Response eliminar(@PathParam("id") int id) throws SQLException
  {
    return controller.eliminar(id);
  }
}
