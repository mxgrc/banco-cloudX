package cl.bancocloud.eventos;
import java.util.concurrent.TimeUnit;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.rabbit.connection.CorrelationData;
import org.springframework.amqp.core.*;
import org.slf4j.*;
@Component
@ConditionalOnProperty(name="banco.messaging.enabled",havingValue="true")
public class OutboxRelay {
 private static final Logger log=LoggerFactory.getLogger(OutboxRelay.class);
 private final JdbcTemplate db; private final KafkaTemplate<String,String> kafka; private final RabbitTemplate rabbit;
 public OutboxRelay(JdbcTemplate db,KafkaTemplate<String,String> kafka,RabbitTemplate rabbit) { this.db=db;this.kafka=kafka;this.rabbit=rabbit; }
 @Scheduled(fixedDelayString="${banco.outbox.delay-ms:2000}") @Transactional
 public void deliver() {
  // SKIP LOCKED permite varias réplicas sin entregar la misma fila simultáneamente.
  var rows=db.queryForList("SELECT * FROM event_outbox WHERE NOT kafka_sent OR (rabbit_required AND NOT rabbit_sent) ORDER BY created_at,id LIMIT 20 FOR UPDATE SKIP LOCKED");
  for(var row:rows) {
   String id=(String)row.get("id"), payload=(String)row.get("payload");
   try {
    if(!Boolean.TRUE.equals(row.get("kafka_sent"))) {
     kafka.send((String)row.get("topic"),(String)row.get("event_key"),payload).get(15,TimeUnit.SECONDS);
     db.update("UPDATE event_outbox SET kafka_sent=true WHERE id=?",id);
    }
    if(Boolean.TRUE.equals(row.get("rabbit_required"))&&!Boolean.TRUE.equals(row.get("rabbit_sent"))) {
     var properties=new MessageProperties();properties.setContentType("application/json");properties.setMessageId(id);properties.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
     var correlation=new CorrelationData(id);
     rabbit.send(Topics.EXCHANGE,"inscripcion.creada",new Message(payload.getBytes(StandardCharsets.UTF_8),properties),correlation);
     if(!correlation.getFuture().get(15,TimeUnit.SECONDS).isAck() || correlation.getReturned()!=null) throw new IllegalStateException("RabbitMQ no confirmó una ruta válida");
     db.update("UPDATE event_outbox SET rabbit_sent=true WHERE id=?",id);
    }
   } catch(InterruptedException e) { Thread.currentThread().interrupt(); throw new IllegalStateException(e); }
   catch(Exception e) { log.warn("Entrega pendiente eventId={} topic={} causa={}",id,row.get("topic"),e.getClass().getSimpleName()); }
  }
 }
}
