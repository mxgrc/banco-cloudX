package cl.bancocloud.admin;
import java.util.*;
import java.util.concurrent.TimeUnit;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;
import org.springframework.context.annotation.Bean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@RestController @RequestMapping("/api/admin/kafka") @PreAuthorize("hasRole('ADMIN')")
public class KafkaController {
 private final AdminClient admin;
 public KafkaController(AdminClient admin) { this.admin=admin; }
 @org.springframework.context.annotation.Configuration
 static class Config {
  @Bean(destroyMethod="close") AdminClient kafkaAdminClient(@Value("${spring.kafka.bootstrap-servers}") String brokers) {
   return AdminClient.create(Map.of("bootstrap.servers",brokers,"request.timeout.ms",5000,"default.api.timeout.ms",10000));
  }
 }
 public record Create(@Pattern(regexp="banco\\.[a-zA-Z0-9._-]{1,200}") @NotBlank String name,@Min(1) @Max(24) int partitions,@Min(1) @Max(3) short replicas,@Min(60000) long retentionMs,@Pattern(regexp="delete|compact|compact,delete") @NotBlank String cleanupPolicy) {}
 public record Update(@Min(1) @Max(24) Integer partitions,@Min(60000) Long retentionMs,@Pattern(regexp="delete|compact|compact,delete") String cleanupPolicy) {}
 @GetMapping("/topics") public Object list() throws Exception { return admin.listTopics().names().get(10,TimeUnit.SECONDS).stream().filter(n->n.startsWith("banco.")).sorted().toList(); }
 @PostMapping("/topics") public void create(@Valid @RequestBody Create request) throws Exception {
  var topic=new NewTopic(request.name(),request.partitions(),request.replicas()).configs(Map.of("retention.ms",Long.toString(request.retentionMs()),"cleanup.policy",request.cleanupPolicy(),"min.insync.replicas",request.replicas()>1?"2":"1"));
  admin.createTopics(List.of(topic)).all().get(10,TimeUnit.SECONDS);
 }
 @GetMapping("/topics/{name}") public Object describe(@PathVariable String name) throws Exception {
  allowed(name); var resource=new ConfigResource(ConfigResource.Type.TOPIC,name);
  var topic=admin.describeTopics(List.of(name)).allTopicNames().get(10,TimeUnit.SECONDS).get(name);
  var config=admin.describeConfigs(List.of(resource)).all().get(10,TimeUnit.SECONDS).get(resource);
  return Map.of("name",name,"partitions",topic.partitions().stream().map(p->Map.of("partition",p.partition(),"leader",p.leader().id(),"replicas",p.replicas().stream().map(n->n.id()).toList(),"isr",p.isr().stream().map(n->n.id()).toList())).toList(),"config",config.entries().stream().filter(e->Set.of("retention.ms","cleanup.policy","min.insync.replicas").contains(e.name())).collect(java.util.stream.Collectors.toMap(ConfigEntry::name,ConfigEntry::value)));
 }
 @PatchMapping("/topics/{name}") public void update(@PathVariable String name,@Valid @RequestBody Update request) throws Exception {
  allowed(name);
  if(request.partitions()!=null) admin.createPartitions(Map.of(name,NewPartitions.increaseTo(request.partitions()))).all().get(10,TimeUnit.SECONDS);
  var changes=new ArrayList<AlterConfigOp>();
  if(request.retentionMs()!=null) changes.add(new AlterConfigOp(new ConfigEntry("retention.ms",request.retentionMs().toString()),AlterConfigOp.OpType.SET));
  if(request.cleanupPolicy()!=null) changes.add(new AlterConfigOp(new ConfigEntry("cleanup.policy",request.cleanupPolicy()),AlterConfigOp.OpType.SET));
  if(!changes.isEmpty()) admin.incrementalAlterConfigs(Map.of(new ConfigResource(ConfigResource.Type.TOPIC,name),changes)).all().get(10,TimeUnit.SECONDS);
 }
 @DeleteMapping("/topics/{name}") public void delete(@PathVariable String name) throws Exception { allowed(name);admin.deleteTopics(List.of(name)).all().get(10,TimeUnit.SECONDS); }
 @GetMapping("/groups") public Object groups() throws Exception { return admin.listConsumerGroups().all().get(10,TimeUnit.SECONDS).stream().filter(g->g.groupId().startsWith("banco-")).map(ConsumerGroupListing::groupId).toList(); }
 @GetMapping("/groups/{group}") public Object group(@PathVariable String group) throws Exception {
  if(!group.matches("banco-[a-zA-Z0-9_-]{1,100}")) throw new IllegalArgumentException("Grupo fuera del ámbito Banco Cloud");
  var description=admin.describeConsumerGroups(List.of(group)).all().get(10,TimeUnit.SECONDS).get(group);
  var offsets=admin.listConsumerGroupOffsets(group).partitionsToOffsetAndMetadata().get(10,TimeUnit.SECONDS);
  var requests=new HashMap<org.apache.kafka.common.TopicPartition,OffsetSpec>(); offsets.keySet().forEach(p->requests.put(p,OffsetSpec.latest()));
  var ends=admin.listOffsets(requests).all().get(10,TimeUnit.SECONDS);
  return Map.of("group",group,"state",description.state().toString(),"members",description.members().stream().map(m->Map.of("clientId",m.clientId(),"memberId",m.consumerId(),"partitions",m.assignment().topicPartitions().stream().map(Object::toString).toList())).toList(),"offsets",offsets.entrySet().stream().map(e->Map.of("topic",e.getKey().topic(),"partition",e.getKey().partition(),"committed",e.getValue().offset(),"lag",Math.max(0,ends.get(e.getKey()).offset()-e.getValue().offset()))).toList());
 }
 private void allowed(String name) { if(!name.matches("banco\\.[a-zA-Z0-9._-]{1,200}")) throw new IllegalArgumentException("Tópico fuera del ámbito Banco Cloud"); }
 @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) public Map<String,String> bad(IllegalArgumentException e) { return Map.of("error",e.getMessage()); }
 @ExceptionHandler(java.util.concurrent.ExecutionException.class) @ResponseStatus(HttpStatus.CONFLICT) public Map<String,String> conflict(Exception e) { return Map.of("error","Kafka rechazó la operación; revise nombre, particiones y estado del clúster"); }
 @ExceptionHandler(java.util.concurrent.TimeoutException.class) @ResponseStatus(HttpStatus.SERVICE_UNAVAILABLE) public Map<String,String> timeout() { return Map.of("error","Kafka no respondió a tiempo"); }
}
