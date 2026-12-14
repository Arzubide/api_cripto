/*
  BaseDatos.java
  Acceso al pool de conexiones definido en META-INF/context.xml.
  Uso:
    try (Connection conexion = BaseDatos.conexion()) { ... }
*/

package cripto.shared;

import java.sql.Connection;
import java.sql.SQLException;
import javax.naming.InitialContext;
import javax.naming.NamingException;
import javax.sql.DataSource;

public final class BaseDatos
{
  private static final String JNDI = "java:comp/env/jdbc/datasource_cripto";
  private static DataSource pool;

  private BaseDatos() {}

  private static synchronized DataSource pool() throws SQLException
  {
    if (pool == null)
    {
      try
      {
        pool = (DataSource) new InitialContext().lookup(JNDI);
      }
      catch (NamingException e)
      {
        throw new SQLException("No se encontró el datasource " + JNDI, e);
      }
    }
    return pool;
  }

  public static Connection conexion() throws SQLException
  {
    return pool().getConnection();
  }
}
