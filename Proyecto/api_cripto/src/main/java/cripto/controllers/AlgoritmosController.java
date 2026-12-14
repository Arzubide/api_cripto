/*
  AlgoritmosController.java
*/

package cripto.controllers;

import javax.ws.rs.core.Response;

import cripto.functions.AlgoritmosFunctions;
import cripto.shared.Respuestas;

public class AlgoritmosController
{
  public Response catalogo()
  {
    return Respuestas.ok(AlgoritmosFunctions.catalogo());
  }
}
