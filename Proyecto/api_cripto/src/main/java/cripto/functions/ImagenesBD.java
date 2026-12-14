/*
  ImagenesBD.java
  Consultas SQL de la tabla "imagenes" (originales y recuperadas).
*/

package cripto.functions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cripto.shared.BaseDatos;

public final class ImagenesBD
{
  private ImagenesBD() {}

  public record Imagen(int idImagen, String nombre, String formato, int ancho, int alto,
                       long tamanoBytes, String origen, Timestamp fechaCreacion) {}

  private static final String COLUMNAS = "id_imagen, nombre, formato, ancho, alto, tamano_bytes, origen, fecha_creacion";

  public static int insertar(String nombre, String formato, int ancho, int alto, String origen, byte[] archivo) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement(
             "INSERT INTO imagenes (nombre, formato, ancho, alto, tamano_bytes, origen, imagen) VALUES (?,?,?,?,?,?,?)",
             Statement.RETURN_GENERATED_KEYS))
    {
      st.setString(1, nombre);
      st.setString(2, formato);
      st.setInt(3, ancho);
      st.setInt(4, alto);
      st.setLong(5, archivo.length);
      st.setString(6, origen);
      st.setBytes(7, archivo);
      st.executeUpdate();
      try (ResultSet rs = st.getGeneratedKeys())
      {
        rs.next();
        return rs.getInt(1);
      }
    }
  }

  public static Optional<Imagen> buscar(int id) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement("SELECT " + COLUMNAS + " FROM imagenes WHERE id_imagen = ?"))
    {
      st.setInt(1, id);
      try (ResultSet rs = st.executeQuery())
      {
        return rs.next() ? Optional.of(leer(rs)) : Optional.empty();
      }
    }
  }

  public static List<Imagen> listar(String origen) throws SQLException
  {
    String sql = "SELECT " + COLUMNAS + " FROM imagenes" + (origen != null ? " WHERE origen = ?" : "") + " ORDER BY id_imagen DESC";
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement(sql))
    {
      if (origen != null)
        st.setString(1, origen);
      List<Imagen> lista = new ArrayList<>();
      try (ResultSet rs = st.executeQuery())
      {
        while (rs.next())
          lista.add(leer(rs));
      }
      return lista;
    }
  }

  /** Bytes del archivo tal como se subió (o como se guardó la recuperada). */
  public static Optional<byte[]> archivo(int id) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement("SELECT imagen FROM imagenes WHERE id_imagen = ?"))
    {
      st.setInt(1, id);
      try (ResultSet rs = st.executeQuery())
      {
        return rs.next() ? Optional.of(rs.getBytes(1)) : Optional.empty();
      }
    }
  }

  public static boolean eliminar(int id) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement("DELETE FROM imagenes WHERE id_imagen = ?"))
    {
      st.setInt(1, id);
      return st.executeUpdate() > 0;
    }
  }

  private static Imagen leer(ResultSet rs) throws SQLException
  {
    return new Imagen(rs.getInt("id_imagen"), rs.getString("nombre"), rs.getString("formato"),
                      rs.getInt("ancho"), rs.getInt("alto"), rs.getLong("tamano_bytes"),
                      rs.getString("origen"), rs.getTimestamp("fecha_creacion"));
  }
}
