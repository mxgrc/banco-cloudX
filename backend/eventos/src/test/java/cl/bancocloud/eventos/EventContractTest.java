package cl.bancocloud.eventos;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;
class EventContractTest {
 private final EventCodec codec=new EventCodec(new ObjectMapper().findAndRegisterModules(),Validation.buildDefaultValidatorFactory().getValidator());
 @Test void roundTripBothContracts() {
  var benefit=new BeneficioEvent(UUID.randomUUID(),1,UUID.randomUUID(),Instant.now(),"CREADO","Viajes",BigDecimal.TEN,true);
  var enrollment=new InscripcionEvent(UUID.randomUUID(),1,UUID.randomUUID(),benefit.beneficioId(),"cliente",Instant.now());
  assertEquals(benefit,codec.decode(codec.encode(benefit),BeneficioEvent.class));
  assertEquals(enrollment,codec.decode(codec.encode(enrollment),InscripcionEvent.class));
 }
 @Test void rejectsBrokenMissingAndUnsupportedPayloads() {
  assertThrows(IllegalArgumentException.class,()->codec.decode("not json",InscripcionEvent.class));
  assertThrows(IllegalArgumentException.class,()->codec.decode("{}",InscripcionEvent.class));
  assertThrows(IllegalArgumentException.class,()->codec.decode("null",InscripcionEvent.class));
  assertThrows(IllegalArgumentException.class,()->codec.encode(new InscripcionEvent(UUID.randomUUID(),2,UUID.randomUUID(),UUID.randomUUID(),"cliente",Instant.now())));
  assertThrows(IllegalArgumentException.class,()->codec.encode(new BeneficioEvent(UUID.randomUUID(),1,UUID.randomUUID(),Instant.now(),"OTRO","Viajes",BigDecimal.TEN,true)));
 }
}
