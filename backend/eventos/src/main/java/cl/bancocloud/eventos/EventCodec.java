package cl.bancocloud.eventos;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
public class EventCodec {
 private final ObjectMapper json; private final Validator validator;
 public EventCodec(ObjectMapper json, Validator validator) { this.json=json; this.validator=validator; }
 public String encode(Object value) {
  validate(value);
  try { return json.writeValueAsString(value); } catch(Exception e) { throw new IllegalArgumentException("Evento no serializable",e); }
 }
 public <T> T decode(String value, Class<T> type) {
  try { T result=json.readValue(value,type); validate(result); return result; }
  catch(Exception e) { throw new IllegalArgumentException("Payload inválido para "+type.getSimpleName(),e); }
 }
 private void validate(Object value) {
  if(value==null || !validator.validate(value).isEmpty()) throw new IllegalArgumentException("Evento incompleto o versión no soportada");
 }
}
