package cl.bancocloud.eventos;
import org.springframework.context.annotation.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validator;
@Configuration
@Import({MessagingConfiguration.class, OutboxRelay.class})
public class EventConfiguration {
 @Bean EventCodec eventCodec(ObjectMapper json,Validator validator) { return new EventCodec(json,validator); }
 @Bean EventPublisher eventPublisher(JdbcTemplate db,EventCodec codec,@Value("${banco.messaging.enabled:false}") boolean enabled) {
  return new EventPublisher(db,codec,enabled);
 }
}
