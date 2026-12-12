/*
  CifradoImagenFunctions.java
  Flujo común para cifrar y descifrar imágenes con CUALQUIER algoritmo (Cifrador).

  Cifrar:
    Base64 -> archivo -> leer imagen -> bytes RGB -> cifrar -> guardar en BD
    -> regresar datos cifrados (exportación) + PNG para visualizar el cifrado

  Descifrar:
    id_cifrada -> leer de BD -> validar algoritmo y modo -> descifrar -> bytes RGB
    -> reconstruir imagen -> guardar en BD (origen DESCIFRADA) -> regresar Base64

  Se cifran los PÍXELES (no el archivo), así la imagen cifrada se puede ver
  y se nota la diferencia entre modos (en ECB se ven los contornos de la imagen original).
*/

package cripto.functions;

import java.awt.image.BufferedImage;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import javax.crypto.BadPaddingException;
import javax.crypto.IllegalBlockSizeException;
import javax.ws.rs.NotFoundException;

import cripto.functions.ImagenFunctions.Imagen;
import cripto.functions.ImagenesBDFunctions.Cifrada;
import cripto.functions.ImagenesBDFunctions.Ids;
import cripto.functions.algorithms.Cifrador;
import cripto.functions.algorithms.Modo;
import cripto.shared.Base64Util;
import cripto.shared.modelos.ResultadoCifrado;
import cripto.shared.modelos.ResultadoDescifrado;

public final class CifradoImagenFunctions
{
  private CifradoImagenFunctions() {}

  private static final SecureRandom RANDOM = new SecureRandom();
  private static final int MUESTRA_RGB = 5;
  private static final String NO_DESCIFRABLE =
      "No se pudo descifrar: los datos están dañados o se cifraron con otra llave";

  public static ResultadoCifrado cifrar(Cifrador cifrador, Modo modo, String nombre, String imagenBase64)
      throws Exception
  {
    validarModo(cifrador, modo);

    // 1. Leer la imagen
    byte[] archivo = Base64Util.decodificar(imagenBase64, "imagen");
    Imagen imagen = ImagenFunctions.leer(archivo, nombre);
    if (nombre == null || nombre.isBlank())
      nombre = "imagen." + imagen.formato();

    // 2. IV aleatorio (solo CBC y CFB). La llave es fija y está dentro de cada algoritmo.
    byte[] iv = modo.usaIV ? aleatorio(cifrador.tamanoBloque()) : null;

    // 3. Píxeles -> bytes RGB -> cifrar
    byte[] rgb = ImagenFunctions.aBytesRGB(imagen.pixeles());
    byte[] cifrado = cifrador.cifrar(rgb, modo, iv);

    // 4. Imagen para visualizar: los primeros ancho*alto*3 bytes cifrados como píxeles (PNG sin pérdida)
    BufferedImage visual = ImagenFunctions.desdeBytesRGB(Arrays.copyOf(cifrado, rgb.length), imagen.ancho(), imagen.alto());
    byte[] png = ImagenFunctions.codificar(visual, "png");

    // 5. Guardar original + cifrada
    Ids ids = ImagenesBDFunctions.guardarCifrado(nombre, imagen.formato(), imagen.ancho(), imagen.alto(), archivo,
        cifrador.nombre(), modo.name(), iv, cifrado);

    ResultadoCifrado r = new ResultadoCifrado();
    r.id_cifrada = ids.idCifrada();
    r.id_imagen = ids.idImagen();
    r.algoritmo = cifrador.nombre();
    r.modo = modo.name();
    r.iv = Base64Util.codificar(iv);
    r.imagen_original = ImagenFunctions.info(imagen, nombre, MUESTRA_RGB);
    r.tamano_cifrado = cifrado.length;
    r.datos_cifrados = Base64Util.codificar(cifrado);
    r.imagen_cifrada = Base64Util.codificar(png);
    return r;
  }

  public static ResultadoDescifrado descifrar(Cifrador cifrador, int idCifrada) throws Exception
  {
    Cifrada registro = ImagenesBDFunctions.obtenerCifrada(idCifrada);
    if (registro == null)
      throw new NotFoundException("No existe la imagen cifrada con id_cifrada=" + idCifrada);

    if (!registro.algoritmo().equals(cifrador.nombre()))
      throw new IllegalArgumentException("La imagen " + idCifrada + " se cifró con " + registro.algoritmo()
          + "; descífrala con /" + registro.algoritmo().toLowerCase() + "/descifrar");

    // El modo NO lo envía el cliente: se usa el mismo con el que se cifró (guardado en la BD)
    Modo modo = Modo.valueOf(registro.modo());
    validarModo(cifrador, modo);

    byte[] rgb;
    try
    {
      rgb = cifrador.descifrar(registro.datos(), modo, registro.iv());
    }
    catch (BadPaddingException | IllegalBlockSizeException e)
    {
      throw new IllegalArgumentException(NO_DESCIFRABLE);
    }
    catch (GeneralSecurityException e)
    {
      throw new IllegalArgumentException("No se pudo descifrar: " + e.getMessage());
    }
    if (rgb.length != registro.ancho() * registro.alto() * 3)
      throw new IllegalArgumentException(NO_DESCIFRABLE);

    // Reconstruir y guardar la imagen recuperada
    String formato = ImagenFunctions.formatoSinPerdida(registro.formatoOriginal());
    byte[] archivo = ImagenFunctions.codificar(ImagenFunctions.desdeBytesRGB(rgb, registro.ancho(), registro.alto()), formato);
    String nombre = "descifrada_" + sinExtension(registro.nombre()) + "." + formato;
    int idImagen = ImagenesBDFunctions.guardarImagen(nombre, formato, registro.ancho(), registro.alto(), archivo, "DESCIFRADA");

    ResultadoDescifrado r = new ResultadoDescifrado();
    r.id_imagen = idImagen;
    r.id_cifrada = idCifrada;
    r.algoritmo = registro.algoritmo();
    r.modo = registro.modo();
    r.nombre = nombre;
    r.formato = formato;
    r.ancho = registro.ancho();
    r.alto = registro.alto();
    r.tamano_bytes = archivo.length;
    r.imagen = Base64Util.codificar(archivo);
    return r;
  }

  private static void validarModo(Cifrador cifrador, Modo modo)
  {
    if (!cifrador.modosSoportados().contains(modo))
      throw new IllegalArgumentException("El modo " + modo + " aún no está disponible para " + cifrador.nombre()
          + ". Modos disponibles: " + cifrador.modosSoportados());
  }

  private static byte[] aleatorio(int tamano)
  {
    byte[] bytes = new byte[tamano];
    RANDOM.nextBytes(bytes);
    return bytes;
  }

  private static String sinExtension(String nombre)
  {
    if (nombre == null || nombre.isBlank())
      return "imagen";
    int punto = nombre.lastIndexOf('.');
    return punto > 0 ? nombre.substring(0, punto) : nombre;
  }
}
