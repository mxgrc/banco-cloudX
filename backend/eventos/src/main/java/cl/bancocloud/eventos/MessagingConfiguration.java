package cl.bancocloud.eventos;
import java.util.*;
import org.springframework.context.annotation.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;
import org.apache.kafka.common.TopicPartition;
import org.springframework.util.backoff.FixedBackOff;
import org.springframework.amqp.core.*;
import org.slf4j.LoggerFactory;
@Configuration
@EnableScheduling
@ConditionalOnProperty(name="banco.messaging.enabled",havingValue="true")
public class MessagingConfiguration {
 @Bean KafkaAdmin.NewTopics bankTopics() {
  return new KafkaAdmin.NewTopics(
   TopicBuilder.name(Topics.BENEFICIOS).partitions(3).replicas(3).config("retention.ms","604800000").config("cleanup.policy","delete").config("min.insync.replicas","2").build(),
   TopicBuilder.name(Topics.INSCRIPCIONES).partitions(6).replicas(3).config("retention.ms","2592000000").config("cleanup.policy","delete").config("min.insync.replicas","2").build(),
   TopicBuilder.name(Topics.BENEFICIOS+".DLT").partitions(3).replicas(3).config("retention.ms","2592000000").config("min.insync.replicas","2").build(),
   TopicBuilder.name(Topics.INSCRIPCIONES+".DLT").partitions(6).replicas(3).config("retention.ms","2592000000").config("min.insync.replicas","2").build());
 }
 @Bean DefaultErrorHandler kafkaErrors(KafkaTemplate<String,String> template) {
  var recoverer=new DeadLetterPublishingRecoverer(template,(record,error)->new TopicPartition(record.topic()+".DLT",record.partition()));
  recoverer.setFailIfSendResultIsError(true);
  var handler=new DefaultErrorHandler(recoverer,new FixedBackOff(1000,2));
  handler.addNotRetryableExceptions(IllegalArgumentException.class);
  handler.setRetryListeners((record,error,attempt)->LoggerFactory.getLogger(MessagingConfiguration.class)
    .warn("Kafka fallo topic={} partition={} offset={} intento={} causa={}",record.topic(),record.partition(),record.offset(),attempt,error.getClass().getSimpleName()));
  return handler;
 }
 @Bean Declarables rabbitTopology() {
  var exchange=new DirectExchange(Topics.EXCHANGE); var dlx=new DirectExchange(Topics.DLX);
  var queue=QueueBuilder.durable(Topics.QUEUE).quorum().deadLetterExchange(Topics.DLX).deadLetterRoutingKey("failed").build();
  var dlq=QueueBuilder.durable(Topics.DLQ).quorum().build();
  return new Declarables(exchange,dlx,queue,dlq,
   BindingBuilder.bind(queue).to(exchange).with("inscripcion.creada"),BindingBuilder.bind(dlq).to(dlx).with("failed"));
 }
}
