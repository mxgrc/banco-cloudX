package cl.bancocloud.eventos;
import org.junit.jupiter.api.*;
import static org.junit.jupiter.api.Assertions.*;
import java.util.*;
import java.time.*;
import java.util.concurrent.*;
import org.apache.kafka.clients.consumer.*;
import org.apache.kafka.common.serialization.*;
import org.springframework.kafka.test.*;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.kafka.core.*;
import org.springframework.kafka.listener.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Validation;
class KafkaFlowTest {
 static EmbeddedKafkaKraftBroker broker;
 static KafkaTemplate<String,String> template;
 static DefaultKafkaProducerFactory<String,String> factory;
 @BeforeAll static void start(){
  broker=new EmbeddedKafkaKraftBroker(1,3,Topics.BENEFICIOS,Topics.INSCRIPCIONES,Topics.BENEFICIOS+".DLT",Topics.INSCRIPCIONES+".DLT");
  broker.brokerProperties(Map.of("auto.create.topics.enable","false"));broker.afterPropertiesSet();
  var props=KafkaTestUtils.producerProps(broker);props.put("acks","all");props.put("enable.idempotence",true);
  factory=new DefaultKafkaProducerFactory<>(props,new StringSerializer(),new StringSerializer());template=new KafkaTemplate<>(factory);
 }
 @AfterAll static void stop(){if(factory!=null)factory.destroy();if(broker!=null)broker.destroy();}
 private Consumer<String,String> consumer(String group,String... topics){
  var props=KafkaTestUtils.consumerProps(group,"false",broker);props.put("auto.offset.reset","earliest");
  var c=new DefaultKafkaConsumerFactory<>(props,new StringDeserializer(),new StringDeserializer()).createConsumer();c.subscribe(List.of(topics));return c;
 }
 @Test void twoIndependentGroupsReceiveBothBusinessTopics() throws Exception {
  template.send(Topics.BENEFICIOS,"benefit-1","{\"event\":\"benefit\"}").get(10,TimeUnit.SECONDS);
  template.send(Topics.INSCRIPCIONES,"benefit-1","{\"event\":\"enrollment\"}").get(10,TimeUnit.SECONDS);
  for(String group:List.of("test-analitica","test-auditoria")) {
   try(var c=consumer(group,Topics.BENEFICIOS,Topics.INSCRIPCIONES)) {
    Set<String> seen=new HashSet<>();long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
    while(seen.size()<2&&System.nanoTime()<until)c.poll(Duration.ofMillis(200)).forEach(record->seen.add(record.topic()));
    assertEquals(Set.of(Topics.BENEFICIOS,Topics.INSCRIPCIONES),seen);c.commitSync();
   }
  }
 }
 @Test void poisonEventGoesToDltAndNextValidEventStillProcesses() throws Exception {
  var props=KafkaTestUtils.consumerProps("test-poison","false",broker);props.put("auto.offset.reset","earliest");
  var cf=new DefaultKafkaConsumerFactory<String,String>(props,new StringDeserializer(),new StringDeserializer());
  var cp=new ContainerProperties(Topics.BENEFICIOS);cp.setAckMode(ContainerProperties.AckMode.RECORD);
  var codec=new EventCodec(new ObjectMapper().findAndRegisterModules(),Validation.buildDefaultValidatorFactory().getValidator());
  var valid=new CountDownLatch(1);
  cp.setMessageListener((MessageListener<String,String>)record->{codec.decode(record.value(),BeneficioEvent.class);valid.countDown();});
  var container=new KafkaMessageListenerContainer<>(cf,cp);container.setCommonErrorHandler(new MessagingConfiguration().kafkaErrors(template));
  container.start();
  try(var dead=consumer("test-dlt",Topics.BENEFICIOS+".DLT")) {
   template.send(Topics.BENEFICIOS,0,"benefit-2","invalid-json").get(10,TimeUnit.SECONDS);
   template.send(Topics.BENEFICIOS,0,"benefit-2",codec.encode(new BeneficioEvent(UUID.randomUUID(),1,UUID.randomUUID(),Instant.now(),"CREADO","Viajes",java.math.BigDecimal.TEN,true))).get(10,TimeUnit.SECONDS);
   assertTrue(valid.await(30,TimeUnit.SECONDS),"El mensaje posterior al defectuoso debe procesarse");
   boolean found=false;long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(30);
   while(!found&&System.nanoTime()<until)for(var record:dead.poll(Duration.ofMillis(200)))if("invalid-json".equals(record.value()))found=true;
   assertTrue(found,"Payload defectuoso conservado en DLT");
  } finally {container.stop();}
 }
}
