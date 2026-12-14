/*
  Respuesta.java
  Mensaje simple que se regresa al cliente REST: {"mensaje": "..."}
  Basado en servicio.Respuesta (Carlos Pineda Guerrero)
*/

package cripto.shared;

public class Respuesta
{
  public String mensaje;

  public Respuesta() {}

  public Respuesta(String mensaje)
  {
    this.mensaje = mensaje;
  }
}
