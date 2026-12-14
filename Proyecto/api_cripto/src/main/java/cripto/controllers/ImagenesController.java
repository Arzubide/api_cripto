/*
  ImagenesController.java
  Carga de imágenes y consulta de metadatos, RGB y hashes.
*/

package cripto.controllers;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.NoSuchElementException;
import javax.ws.rs.core.MediaType;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.StreamingOutput;

import cripto.functions.CodecImagen;
import cripto.functions.ImagenFunctions;
import cripto.functions.ImagenesBD;
import cripto.shared.Respuestas;

public class ImagenesController
{
  public Response subir(InputStream archivo, String nombre) throws SQLException, IOException
  {
    if (archivo == null)
      throw new IllegalArgumentException("Manda la imagen como multipart/form-data en el campo 'archivo'");
    byte[] bytes = leerConLimite(archivo);
    return Response.status(201).type(MediaType.APPLICATION_JSON)
                   .entity(ImagenFunctions.subir(nombreSeguro(nombre), bytes)).build();
  }

  public Response listar(String origen) throws SQLException
  {
    return Respuestas.ok(ImagenFunctions.listar(origen));
  }

  public Response metadatos(int id) throws SQLException
  {
    return Respuestas.ok(ImagenFunctions.metadatos(id));
  }

  public Response archivo(int id, boolean descargar) throws SQLException
  {
    ImagenFunctions.Archivo a = ImagenFunctions.archivo(id);
    return Respuestas.archivo(a.bytes(), CodecImagen.tipoMime(a.imagen().formato()), a.imagen().nombre(), descargar);
  }

  public Response rgb(int id, int x, int y, Integer ancho, Integer alto) throws SQLException
  {
    return Respuestas.ok(ImagenFunctions.rgb(id, x, y, ancho, alto));
  }

  public Response rgbCsv(int id) throws SQLException
  {
    ImagenesBD.Imagen img = ImagenesBD.buscar(id).orElseThrow(() -> new NoSuchElementException("No existe la imagen " + id));
    StreamingOutput salida = out ->
    {
      try
      {
        ImagenFunctions.rgbCsv(id, out);
      }
      catch (SQLException e)
      {
        throw new IOException(e);
      }
    };
    String nombre = img.nombre().replaceAll("\\.[^.]*$", "") + "_rgb.csv";
    return Response.ok(salida, new MediaType("text", "csv", StandardCharsets.UTF_8.name()))
                   .header("Content-Disposition", "attachment; filename=\"" + nombre + "\"")
                   .build();
  }

  public Response comparar(int idA, int idB) throws SQLException
  {
    return Respuestas.ok(ImagenFunctions.comparar(idA, idB));
  }

  public Response eliminar(int id) throws SQLException
  {
    if (!ImagenesBD.eliminar(id))
      throw new NoSuchElementException("No existe la imagen " + id);
    return Respuestas.mensaje("Imagen " + id + " eliminada");
  }

  /** Lee el archivo subido sin pasar del límite (para no llenar la memoria). */
  static byte[] leerConLimite(InputStream in) throws IOException
  {
    byte[] bytes = in.readNBytes(ImagenFunctions.MAX_BYTES + 1);
    if (bytes.length > ImagenFunctions.MAX_BYTES)
      throw new IllegalArgumentException("El archivo excede " + ImagenFunctions.MAX_BYTES / 1024 / 1024 + " MB");
    return bytes;
  }

  /** Quita rutas y caracteres raros del nombre que manda el navegador. */
  static String nombreSeguro(String nombre)
  {
    if (nombre == null)
      return null;
    String n = new String(nombre.getBytes(StandardCharsets.ISO_8859_1), StandardCharsets.UTF_8); // Jersey lo lee en ISO-8859-1
    n = n.replaceAll("^.*[\\\\/]", "").replaceAll("[\\p{Cntrl}\"]", "").trim();
    if (n.length() > 200)
      n = n.substring(n.length() - 200);
    return n.isEmpty() ? null : n;
  }
}
