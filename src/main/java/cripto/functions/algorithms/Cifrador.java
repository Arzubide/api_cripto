/*
  Cifrador.java
  Contrato que implementa cada algoritmo (AES, DES, Hill...).
  El flujo de imágenes (CifradoImagenFunctions) solo conoce esta interfaz,
  así que agregar un algoritmo = crear una clase que la implemente.

  Cada algoritmo usa su propia LLAVE FIJA, definida dentro de su clase:
  el cliente no envía ni recibe llaves.
*/

package cripto.functions.algorithms;

import java.security.GeneralSecurityException;
import java.util.Set;

public interface Cifrador
{
  /** Nombre tal como se guarda en la BD: AES, DES, HILL, RSA. */
  String nombre();

  /** Tamaño de bloque en bytes (también es el tamaño del IV). */
  int tamanoBloque();

  Set<Modo> modosSoportados();

  /** iv es null en ECB. */
  byte[] cifrar(byte[] datos, Modo modo, byte[] iv) throws GeneralSecurityException;

  byte[] descifrar(byte[] datos, Modo modo, byte[] iv) throws GeneralSecurityException;
}
