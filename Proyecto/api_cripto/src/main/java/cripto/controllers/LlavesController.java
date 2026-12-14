/*
  LlavesController.java
  Generación y validación de llaves.
*/

package cripto.controllers;

import java.util.Map;
import javax.ws.rs.core.Response;

import cripto.functions.LlaveFunctions;
import cripto.functions.cifrado.Algoritmo;
import cripto.functions.cifrado.Rsa;
import cripto.shared.Respuestas;

public class LlavesController
{
  /**
   * Cuerpo de POST /llaves/validar.
   * uso: "cifrar" o "descifrar" (solo importa en RSA).
   * Para comprobar que dos llaves RSA son pareja manda llavePublica y llavePrivada.
   */
  public record SolicitudValidar(String algoritmo, String llave, String uso, String llavePublica, String llavePrivada) {}

  public Response generar(String algoritmo, Integer tamano)
  {
    return Respuestas.ok(LlaveFunctions.generar(Algoritmo.de(algoritmo), tamano));
  }

  public Response validar(SolicitudValidar s)
  {
    if (s == null)
      throw new IllegalArgumentException("Falta el cuerpo JSON {algoritmo, llave}");
    Algoritmo algoritmo = Algoritmo.de(s.algoritmo());

    if (algoritmo == Algoritmo.RSA && s.llavePublica() != null && s.llavePrivada() != null)
    {
      Map<String, Object> pub = LlaveFunctions.validar(algoritmo, s.llavePublica(), "cifrar");
      Map<String, Object> priv = LlaveFunctions.validar(algoritmo, s.llavePrivada(), "descifrar");
      boolean ambas = (boolean) pub.get("valida") && (boolean) priv.get("valida");
      boolean par = false;
      if (ambas)
      {
        Rsa.LlavePublica kp = LlaveFunctions.rsaPublica(s.llavePublica());
        Rsa.LlavePrivada ks = LlaveFunctions.rsaPrivada(s.llavePrivada());
        par = LlaveFunctions.esParRsa(kp, ks);
      }
      return Respuestas.ok(Map.of(
          "algoritmo", "RSA",
          "publica", pub,
          "privada", priv,
          "sonPareja", par,
          "valida", ambas && par,
          "mensaje", !ambas ? "Alguna de las llaves no es válida" : par ? "Las llaves forman un par válido: (m^e)^d ≡ m (mod n)"
                                                                         : "Las llaves no son pareja"));
    }
    return Respuestas.ok(LlaveFunctions.validar(algoritmo, s.llave(), s.uso()));
  }
}
