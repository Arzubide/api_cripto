/*
  CifradasBD.java
  Consultas SQL de la tabla "imagenes_cifradas". La llave NUNCA se guarda.
*/

package cripto.functions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import cripto.shared.BaseDatos;

public final class CifradasBD
{
  private CifradasBD() {}

  /** Metadatos de una imagen cifrada (sin los bytes cifrados). */
  public record Cifrada(int idCifrada, Integer idImagen, String algoritmo, String modo, byte[] iv,
                        String contenido, String parametros, String nombreOriginal,
                        String formatoOriginal, int ancho, int alto, long tamanoBytes,
                        Long tamanoPlano, String sha256Plano, Timestamp fechaCreacion) {}

  private static final String COLUMNAS =
      "id_cifrada, id_imagen, algoritmo, modo, iv, contenido, parametros, nombre_original, formato_original, "
      + "ancho, alto, tamano_bytes, tamano_plano, sha256_plano, fecha_creacion";

  public static int insertar(Cifrada m, byte[] datos) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement(
             "INSERT INTO imagenes_cifradas (id_imagen, algoritmo, modo, iv, contenido, parametros, nombre_original, "
             + "formato_original, ancho, alto, tamano_bytes, tamano_plano, sha256_plano, datos) "
             + "VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
             Statement.RETURN_GENERATED_KEYS))
    {
      if (m.idImagen() != null) st.setInt(1, m.idImagen()); else st.setNull(1, Types.INTEGER);
      st.setString(2, m.algoritmo());
      st.setString(3, m.modo());
      st.setBytes(4, m.iv());
      st.setString(5, m.contenido());
      st.setString(6, m.parametros());
      st.setString(7, m.nombreOriginal());
      st.setString(8, m.formatoOriginal());
      st.setInt(9, m.ancho());
      st.setInt(10, m.alto());
      st.setLong(11, datos.length);
      if (m.tamanoPlano() != null) st.setLong(12, m.tamanoPlano()); else st.setNull(12, Types.BIGINT);
      st.setString(13, m.sha256Plano());
      st.setBytes(14, datos);
      st.executeUpdate();
      try (ResultSet rs = st.getGeneratedKeys())
      {
        rs.next();
        return rs.getInt(1);
      }
    }
  }

  public static Optional<Cifrada> buscar(int id) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement("SELECT " + COLUMNAS + " FROM imagenes_cifradas WHERE id_cifrada = ?"))
    {
      st.setInt(1, id);
      try (ResultSet rs = st.executeQuery())
      {
        return rs.next() ? Optional.of(leer(rs)) : Optional.empty();
      }
    }
  }

  public static List<Cifrada> listar(Integer idImagen) throws SQLException
  {
    String sql = "SELECT " + COLUMNAS + " FROM imagenes_cifradas"
                 + (idImagen != null ? " WHERE id_imagen = ?" : "") + " ORDER BY id_cifrada DESC";
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement(sql))
    {
      if (idImagen != null)
        st.setInt(1, idImagen);
      List<Cifrada> lista = new ArrayList<>();
      try (ResultSet rs = st.executeQuery())
      {
        while (rs.next())
          lista.add(leer(rs));
      }
      return lista;
    }
  }

  public static Optional<byte[]> datos(int id) throws SQLException
  {
    try (Connection c = BaseDatos.conexion();
         PreparedStatement st = c.prepareStatement("SELECT datos FROM imagenes_cifradas WHERE id_cifrada = ?"))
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
         PreparedStatement st = c.prepareStatement("DELETE FROM imagenes_cifradas WHERE id_cifrada = ?"))
    {
      st.setInt(1, id);
      return st.executeUpdate() > 0;
    }
  }

  private static Cifrada leer(ResultSet rs) throws SQLException
  {
    int idImagen = rs.getInt("id_imagen");
    Integer idImg = rs.wasNull() ? null : idImagen;
    long plano = rs.getLong("tamano_plano");
    Long tamPlano = rs.wasNull() ? null : plano;
    return new Cifrada(rs.getInt("id_cifrada"), idImg, rs.getString("algoritmo"), rs.getString("modo"),
                       rs.getBytes("iv"), rs.getString("contenido"), rs.getString("parametros"),
                       rs.getString("nombre_original"), rs.getString("formato_original"),
                       rs.getInt("ancho"), rs.getInt("alto"), rs.getLong("tamano_bytes"),
                       tamPlano, rs.getString("sha256_plano"), rs.getTimestamp("fecha_creacion"));
  }
}
