package cl.bancocloud.analitica;
import cl.bancocloud.eventos.*;
import org.springframework.stereotype.Component;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.core.Message;
import java.nio.charset.StandardCharsets;
import org.slf4j.*;
@Component
public class EventListeners {
 private final AnalyticsService service; private final EventCodec codec;
 private static final Logger log=LoggerFactory.getLogger(EventListeners.class);
 public EventListeners(AnalyticsService service,EventCodec codec) { this.service=service;this.codec=codec; }
 @KafkaListener(topics=Topics.BENEFICIOS,groupId="banco-analitica-v1")
 public void benefit(String json) { service.benefit(codec.decode(json,BeneficioEvent.class),"analitica"); }
 @KafkaListener(topics=Topics.INSCRIPCIONES,groupId="banco-analitica-v1")
 public void enrollment(String json) { service.enrollment(codec.decode(json,InscripcionEvent.class),"analitica"); }
 @KafkaListener(topics=Topics.BENEFICIOS,groupId="banco-auditoria-v1")
 public void auditBenefit(String json) { service.benefit(codec.decode(json,BeneficioEvent.class),"auditoria"); }
 @KafkaListener(topics=Topics.INSCRIPCIONES,groupId="banco-auditoria-v1")
 public void auditEnrollment(String json) { service.enrollment(codec.decode(json,InscripcionEvent.class),"auditoria"); }
 @RabbitListener(queues=Topics.QUEUE)
 public void notification(Message message) {
  try { var event=codec.decode(new String(message.getBody(),StandardCharsets.UTF_8),InscripcionEvent.class);service.notification(event);log.info("Notificación registrada eventId={}",event.eventId()); }
  catch(RuntimeException e) { log.warn("RabbitMQ fallo messageId={} causa={}; se aplicarán reintentos y DLQ",message.getMessageProperties().getMessageId(),e.getClass().getSimpleName());throw e; }
 }
}
