/*
  EstadoFunctions.java
  Consulta la base de datos para verificar la conexión.
*/

package cripto.functions;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

import cripto.shared.BaseDatos;

public final class EstadoFunctions
{
  private EstadoFunctions() {}

  /** Regresa los nombres de las tablas de la BD "cripto". */
  public static List<String> tablas() throws SQLException
  {
    List<String> tablas = new ArrayList<>();
    try (Connection conexion = BaseDatos.conexion();
         PreparedStatement stmt = conexion.prepareStatement(
             "SELECT table_name FROM information_schema.tables WHERE table_schema = DATABASE() ORDER BY table_name");
         ResultSet rs = stmt.executeQuery())
    {
      while (rs.next())
        tablas.add(rs.getString(1));
    }
    return tablas;
  }
}
