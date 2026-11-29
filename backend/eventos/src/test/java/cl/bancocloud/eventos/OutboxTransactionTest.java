package cl.bancocloud.eventos;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.core.io.ClassPathResource;
import org.springframework.transaction.support.TransactionTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
import java.util.UUID;
import java.time.Instant;
class OutboxTransactionTest {
 JdbcTemplate db; EventPublisher events; TransactionTemplate tx;
 @BeforeEach void setup() {
  var source=new DriverManagerDataSource("jdbc:h2:mem:"+UUID.randomUUID()+";DB_CLOSE_DELAY=-1","sa","");
  new ResourceDatabasePopulator(new ClassPathResource("messaging-schema.sql")).execute(source);
  db=new JdbcTemplate(source);db.execute("CREATE TABLE business_change(id VARCHAR(36) PRIMARY KEY)");
  tx=new TransactionTemplate(new DataSourceTransactionManager(source));
  events=new EventPublisher(db,new EventCodec(new ObjectMapper().findAndRegisterModules(),Validation.buildDefaultValidatorFactory().getValidator()),true);
 }
 private InscripcionEvent event(){return new InscripcionEvent(UUID.randomUUID(),1,UUID.randomUUID(),UUID.randomUUID(),"cliente",Instant.now());}
 @Test void rollbackRemovesBusinessChangeAndPendingEvent() {
  assertThrows(IllegalStateException.class,()->tx.executeWithoutResult(status->{db.update("INSERT INTO business_change VALUES (?)",UUID.randomUUID().toString());events.publish(event());throw new IllegalStateException("rollback");}));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM event_outbox",Integer.class));
  assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM business_change",Integer.class));
 }
 @Test void committedEventRemainsPendingForBothBrokers() {
  tx.executeWithoutResult(status->events.publish(event()));
  assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM event_outbox WHERE rabbit_required AND NOT rabbit_sent AND NOT kafka_sent",Integer.class));
 }
 @Test void publishingOutsideBusinessTransactionFails() {assertThrows(IllegalStateException.class,()->events.publish(event()));}
}
