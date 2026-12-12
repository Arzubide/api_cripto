/*
  ImagenesBDFunctions.java
  Consultas a las tablas "imagenes" e "imagenes_cifradas".
*/

package cripto.functions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;

import cripto.shared.BaseDatos;

public final class ImagenesBDFunctions
{
  private ImagenesBDFunctions() {}

  /** Registro de imagenes_cifradas (con el nombre de la imagen original). */
  public record Cifrada(int idCifrada, Integer idImagen, String nombre, String algoritmo, String modo, byte[] iv,
                        String formatoOriginal, int ancho, int alto, byte[] datos) {}

  public record Ids(int idImagen, int idCifrada) {}

  /** Guarda la imagen original y su versión cifrada en una sola transacción. */
  public static Ids guardarCifrado(String nombre, String formato, int ancho, int alto, byte[] archivo,
                                   String algoritmo, String modo, byte[] iv, byte[] cifrado) throws SQLException
  {
    try (Connection conexion = BaseDatos.conexion())
    {
      conexion.setAutoCommit(false);
      try
      {
        int idImagen = insertarImagen(conexion, nombre, formato, ancho, alto, archivo, "ORIGINAL");

        int idCifrada;
        try (PreparedStatement stmt = conexion.prepareStatement(
            "INSERT INTO imagenes_cifradas (id_imagen, algoritmo, modo, iv, formato_original, ancho, alto, tamano_bytes, datos) "
                + "VALUES (?,?,?,?,?,?,?,?,?)", Statement.RETURN_GENERATED_KEYS))
        {
          stmt.setInt(1, idImagen);
          stmt.setString(2, algoritmo);
          if (modo != null) stmt.setString(3, modo); else stmt.setNull(3, Types.VARCHAR);
          if (iv != null) stmt.setBytes(4, iv); else stmt.setNull(4, Types.VARBINARY);
          stmt.setString(5, formato);
          stmt.setInt(6, ancho);
          stmt.setInt(7, alto);
          stmt.setLong(8, cifrado.length);
          stmt.setBytes(9, cifrado);
          stmt.executeUpdate();
          idCifrada = idGenerado(stmt);
        }

        conexion.commit();
        return new Ids(idImagen, idCifrada);
      }
      catch (SQLException | RuntimeException e)
      {
        conexion.rollback();
        throw e;
      }
      finally
      {
        conexion.setAutoCommit(true);
      }
    }
  }

  /** Guarda una imagen sin cifrar (origen ORIGINAL o DESCIFRADA). */
  public static int guardarImagen(String nombre, String formato, int ancho, int alto, byte[] archivo, String origen)
      throws SQLException
  {
    try (Connection conexion = BaseDatos.conexion())
    {
      return insertarImagen(conexion, nombre, formato, ancho, alto, archivo, origen);
    }
  }

  /** Regresa null si no existe. */
  public static Cifrada obtenerCifrada(int idCifrada) throws SQLException
  {
    try (Connection conexion = BaseDatos.conexion();
         PreparedStatement stmt = conexion.prepareStatement(
             "SELECT c.id_imagen, i.nombre, c.algoritmo, c.modo, c.iv, c.formato_original, c.ancho, c.alto, c.datos "
                 + "FROM imagenes_cifradas c LEFT JOIN imagenes i ON i.id_imagen = c.id_imagen WHERE c.id_cifrada = ?"))
    {
      stmt.setInt(1, idCifrada);
      try (ResultSet rs = stmt.executeQuery())
      {
        if (!rs.next())
          return null;
        return new Cifrada(idCifrada, (Integer) rs.getObject(1), rs.getString(2), rs.getString(3), rs.getString(4),
            rs.getBytes(5), rs.getString(6), rs.getInt(7), rs.getInt(8), rs.getBytes(9));
      }
    }
  }

  private static int insertarImagen(Connection conexion, String nombre, String formato, int ancho, int alto,
                                    byte[] archivo, String origen) throws SQLException
  {
    try (PreparedStatement stmt = conexion.prepareStatement(
        "INSERT INTO imagenes (nombre, formato, ancho, alto, tamano_bytes, origen, imagen) VALUES (?,?,?,?,?,?,?)",
        Statement.RETURN_GENERATED_KEYS))
    {
      stmt.setString(1, nombre);
      stmt.setString(2, formato);
      stmt.setInt(3, ancho);
      stmt.setInt(4, alto);
      stmt.setLong(5, archivo.length);
      stmt.setString(6, origen);
      stmt.setBytes(7, archivo);
      stmt.executeUpdate();
      return idGenerado(stmt);
    }
  }

  private static int idGenerado(PreparedStatement stmt) throws SQLException
  {
    try (ResultSet rs = stmt.getGeneratedKeys())
    {
      if (!rs.next())
        throw new SQLException("No se pudo obtener el id generado");
      return rs.getInt(1);
    }
  }
}
