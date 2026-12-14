/*
  HolaController.java
  CONTROLLER: recibe los datos de la route, valida, llama a las functions
  y arma la respuesta HTTP (usando cripto.shared.Respuestas).
*/

package cripto.controllers;

import javax.ws.rs.core.Response;

import cripto.functions.HolaFunctions;
import cripto.shared.Respuestas;

public class HolaController
{
  public Response saludar()
  {
    return Respuestas.mensaje(HolaFunctions.saludo());
  }
}
