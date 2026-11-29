package cl.bancocloud.admin;
import java.util.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.amqp.core.*;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.connection.ConnectionFactory;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.http.HttpStatus;
@RestController @RequestMapping("/api/admin/rabbit") @PreAuthorize("hasRole('ADMIN')")
public class RabbitController {
 private final RabbitAdmin admin;
 public RabbitController(ConnectionFactory connection) { admin=new RabbitAdmin(connection); }
 public record QueueRequest(@NotBlank @Pattern(regexp="banco[.][a-zA-Z0-9._-]{1,200}") String name) {}
 public record ExchangeRequest(@NotBlank @Pattern(regexp="banco[.][a-zA-Z0-9._-]{1,200}") String name,@NotBlank @Pattern(regexp="direct|topic|fanout") String type) {}
 public record BindingRequest(@NotBlank String queue,@NotBlank String exchange,@NotNull @Size(max=255) String routingKey) {}
 @PostMapping("/queues") public void queue(@Valid @RequestBody QueueRequest body) { admin.declareQueue(QueueBuilder.durable(body.name()).quorum().deadLetterExchange(cl.bancocloud.eventos.Topics.DLX).deadLetterRoutingKey("failed").build()); }
 @GetMapping("/queues/{name}") public Object inspect(@PathVariable String name) { allowed(name);var info=admin.getQueueProperties(name);return info==null?Map.of("exists",false):info; }
 @DeleteMapping("/queues/{name}") public Object deleteQueue(@PathVariable String name) { allowed(name);admin.deleteQueue(name,true,true);return Map.of("deleted",true); }
 @PostMapping("/exchanges") public void exchange(@Valid @RequestBody ExchangeRequest body) { admin.declareExchange(new CustomExchange(body.name(),body.type(),true,false)); }
 @DeleteMapping("/exchanges/{name}") public Object deleteExchange(@PathVariable String name) { allowed(name);return Map.of("deleted",admin.deleteExchange(name)); }
 @PostMapping("/bindings") public void bind(@Valid @RequestBody BindingRequest body) { admin.declareBinding(binding(body)); }
 @DeleteMapping("/bindings") public void unbind(@Valid @RequestBody BindingRequest body) { admin.removeBinding(binding(body)); }
 private Binding binding(BindingRequest b) { allowed(b.queue());allowed(b.exchange());return new Binding(b.queue(),Binding.DestinationType.QUEUE,b.exchange(),b.routingKey(),Map.of()); }
 private void allowed(String name) { if(!name.matches("banco[.][a-zA-Z0-9._-]{1,200}")) throw new IllegalArgumentException("Recurso fuera de Banco Cloud"); }
 @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST) public Map<String,String> bad(IllegalArgumentException e) { return Map.of("error",e.getMessage()); }
}
