/*
  CifradasController.java
  Cifrado, descifrado, visualización y exportación de imágenes cifradas.
*/

package cripto.controllers;

import java.io.IOException;
import java.io.InputStream;
import java.sql.SQLException;
import java.util.Base64;
import java.util.Map;
import java.util.NoSuchElementException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;

import cripto.functions.CifradasBD;
import cripto.functions.CifradoFunctions;
import cripto.functions.ImagenFunctions;
import cripto.shared.Respuestas;

public class CifradasController
{
  /** Cuerpo de POST /cifradas. modo se ignora en RSA; iv es opcional (si falta se genera). */
  public record SolicitudCifrar(Integer idImagen, String algoritmo, String modo, String llave, String iv, String contenido) {}

  /** Cuerpo de POST /cifradas/{id}/descifrar. iv es opcional: por default se usa el guardado al cifrar. */
  public record SolicitudDescifrar(String llave, String iv) {}

  public Response cifrar(SolicitudCifrar s, boolean incluirVista) throws SQLException
  {
    if (s == null || s.idImagen() == null)
      throw new IllegalArgumentException("Falta idImagen (sube primero la imagen en POST /imagenes)");
    Map<String, Object> r = CifradoFunctions.cifrar(s.idImagen(), s.algoritmo(), s.modo(), s.llave(), s.iv(), s.contenido());
    if (incluirVista)
      r.put("vistaBase64", "data:image/png;base64," + Base64.getEncoder().encodeToString(CifradoFunctions.vista((int) r.get("idCifrada"))));
    return Response.status(201).type(MediaType.APPLICATION_JSON).entity(r).build();
  }

  /** Sube la imagen y la cifra en una sola petición multipart. */
  public Response subirYCifrar(InputStream archivo, String nombre, String algoritmo, String modo, String llave,
                               String iv, String contenido, boolean incluirVista) throws SQLException, IOException
  {
    if (archivo == null)
      throw new IllegalArgumentException("Manda la imagen como multipart/form-data en el campo 'archivo'");
    Map<String, Object> imagen = ImagenFunctions.subir(ImagenesController.nombreSeguro(nombre),
                                                       ImagenesController.leerConLimite(archivo));
    int idImagen = (int) imagen.get("idImagen");
    Map<String, Object> r = CifradoFunctions.cifrar(idImagen, algoritmo, modo, llave, iv, contenido);
    r.put("imagen", imagen);
    if (incluirVista)
      r.put("vistaBase64", "data:image/png;base64," + Base64.getEncoder().encodeToString(CifradoFunctions.vista((int) r.get("idCifrada"))));
    return Response.status(201).type(MediaType.APPLICATION_JSON).entity(r).build();
  }

  public Response descifrar(int id, SolicitudDescifrar s) throws SQLException
  {
    if (s == null)
      throw new IllegalArgumentException("Falta el cuerpo JSON {\"llave\": \"...\"}");
    return Respuestas.ok(CifradoFunctions.descifrar(id, s.llave(), s.iv()));
  }

  public Response listar(Integer idImagen) throws SQLException
  {
    return Respuestas.ok(CifradoFunctions.listar(idImagen));
  }

  public Response metadatos(int id) throws SQLException
  {
    return Respuestas.ok(CifradoFunctions.describir(buscar(id)));
  }

  public Response vista(int id) throws SQLException
  {
    return Response.ok(CifradoFunctions.vista(id), "image/png").build();
  }

  public Response datos(int id) throws SQLException
  {
    CifradasBD.Cifrada m = buscar(id);
    byte[] datos = CifradasBD.datos(id).orElseThrow();
    String nombre = "cifrada_" + id + "_" + m.algoritmo().toLowerCase() + (m.modo() != null ? "_" + m.modo().toLowerCase() : "") + ".bin";
    return Respuestas.archivo(datos, MediaType.APPLICATION_OCTET_STREAM, nombre, true);
  }

  public Response exportar(int id) throws SQLException
  {
    CifradoFunctions.Exportacion e = CifradoFunctions.exportar(id);
    String nombre = "cifrada_" + id + "_" + e.algoritmo().toLowerCase() + (e.modo() != null ? "_" + e.modo().toLowerCase() : "") + ".json";
    return Response.ok(e, MediaType.APPLICATION_JSON)
                   .header("Content-Disposition", "attachment; filename=\"" + nombre + "\"")
                   .build();
  }

  public Response importar(CifradoFunctions.Exportacion e) throws SQLException
  {
    return Response.status(201).type(MediaType.APPLICATION_JSON).entity(CifradoFunctions.importar(e)).build();
  }

  public Response eliminar(int id) throws SQLException
  {
    if (!CifradasBD.eliminar(id))
      throw new NoSuchElementException("No existe la imagen cifrada " + id);
    return Respuestas.mensaje("Imagen cifrada " + id + " eliminada");
  }

  private static CifradasBD.Cifrada buscar(int id) throws SQLException
  {
    return CifradasBD.buscar(id).orElseThrow(() -> new NoSuchElementException("No existe la imagen cifrada " + id));
  }
}
