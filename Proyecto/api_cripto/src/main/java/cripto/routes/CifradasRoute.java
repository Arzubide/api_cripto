/*
  CifradasRoute.java
  POST   /cripto/api/cifradas                   cifrar una imagen ya subida (JSON)
  POST   /cripto/api/cifradas/directo           subir + cifrar en una sola petición (multipart)
  GET    /cripto/api/cifradas?idImagen=1         listar
  GET    /cripto/api/cifradas/{id}               metadatos
  GET    /cripto/api/cifradas/{id}/vista         los bytes cifrados dibujados como PNG
  GET    /cripto/api/cifradas/{id}/datos         bytes cifrados crudos (.bin)
  GET    /cripto/api/cifradas/{id}/exportar      archivo .json con datos + parámetros (sin la llave)
  POST   /cripto/api/cifradas/importar           sube un .json exportado
  POST   /cripto/api/cifradas/{id}/descifrar     descifra, guarda la recuperada y compara SHA-256
  DELETE /cripto/api/cifradas/{id}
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

import cripto.controllers.CifradasController;
import cripto.functions.CifradoFunctions;

@Path("cifradas")
public class CifradasRoute
{
  private final CifradasController controller = new CifradasController();

  @POST
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response cifrar(CifradasController.SolicitudCifrar solicitud,
                         @QueryParam("incluirVista") @DefaultValue("false") boolean incluirVista) throws SQLException
  {
    return controller.cifrar(solicitud, incluirVista);
  }

  @POST
  @Path("directo")
  @Consumes(MediaType.MULTIPART_FORM_DATA)
  @Produces(MediaType.APPLICATION_JSON)
  public Response subirYCifrar(@FormDataParam("archivo") InputStream archivo,
                               @FormDataParam("archivo") FormDataContentDisposition info,
                               @FormDataParam("algoritmo") String algoritmo,
                               @FormDataParam("modo") String modo,
                               @FormDataParam("llave") String llave,
                               @FormDataParam("iv") String iv,
                               @FormDataParam("contenido") String contenido,
                               @QueryParam("incluirVista") @DefaultValue("true") boolean incluirVista) throws SQLException, IOException
  {
    return controller.subirYCifrar(archivo, info == null ? null : info.getFileName(), algoritmo, modo, llave, iv, contenido, incluirVista);
  }

  @GET
  @Produces(MediaType.APPLICATION_JSON)
  public Response listar(@QueryParam("idImagen") Integer idImagen) throws SQLException
  {
    return controller.listar(idImagen);
  }

  @GET
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public Response metadatos(@PathParam("id") int id) throws SQLException
  {
    return controller.metadatos(id);
  }

  @GET
  @Path("{id}/vista")
  @Produces("image/png")
  public Response vista(@PathParam("id") int id) throws SQLException
  {
    return controller.vista(id);
  }

  @GET
  @Path("{id}/datos")
  public Response datos(@PathParam("id") int id) throws SQLException
  {
    return controller.datos(id);
  }

  @GET
  @Path("{id}/exportar")
  @Produces(MediaType.APPLICATION_JSON)
  public Response exportar(@PathParam("id") int id) throws SQLException
  {
    return controller.exportar(id);
  }

  @POST
  @Path("importar")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response importar(CifradoFunctions.Exportacion exportacion) throws SQLException
  {
    return controller.importar(exportacion);
  }

  @POST
  @Path("{id}/descifrar")
  @Consumes(MediaType.APPLICATION_JSON)
  @Produces(MediaType.APPLICATION_JSON)
  public Response descifrar(@PathParam("id") int id, CifradasController.SolicitudDescifrar solicitud) throws SQLException
  {
    return controller.descifrar(id, solicitud);
  }

  @DELETE
  @Path("{id}")
  @Produces(MediaType.APPLICATION_JSON)
  public Response eliminar(@PathParam("id") int id) throws SQLException
  {
    return controller.eliminar(id);
  }
}
