/*
  JsonConfig.java
  ObjectMapper compartido por toda la API (mismo formato de fecha que el código base).
  Jersey lo usa automáticamente para serializar las respuestas y leer los cuerpos JSON.
  Los byte[] (imágenes) viajan en JSON como texto Base64.
*/

package cripto.shared;

import java.text.SimpleDateFormat;
import javax.ws.rs.ext.ContextResolver;
import javax.ws.rs.ext.Provider;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;

@Provider
public class JsonConfig implements ContextResolver<ObjectMapper>
{
  public static final ObjectMapper MAPPER = new ObjectMapper()
      .setDateFormat(new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS"))
      .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

  static
  {
    // Jackson limita los textos a 20 MB; una imagen grande en Base64 lo supera.
    MAPPER.getFactory().setStreamReadConstraints(
        StreamReadConstraints.builder().maxStringLength(Integer.MAX_VALUE).build());
  }

  @Override
  public ObjectMapper getContext(Class<?> type)
  {
    return MAPPER;
  }
}
