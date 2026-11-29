package cl.bancocloud.eventos;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionSynchronizationManager;
/** Inserta el evento en la MISMA transacción SQL que el cambio de negocio. */
public class EventPublisher {
 private final JdbcTemplate db; private final EventCodec codec; private final boolean enabled;
 public EventPublisher(JdbcTemplate db, EventCodec codec, boolean enabled) { this.db=db; this.codec=codec; this.enabled=enabled; }
 public void publish(BeneficioEvent e) { save(e.eventId().toString(),Topics.BENEFICIOS,e.beneficioId().toString(),codec.encode(e),false); }
 public void publish(InscripcionEvent e) { save(e.eventId().toString(),Topics.INSCRIPCIONES,e.beneficioId().toString(),codec.encode(e),true); }
 private void save(String id,String topic,String key,String payload,boolean rabbit) {
  if(!enabled) return;
  if(!TransactionSynchronizationManager.isActualTransactionActive()) throw new IllegalStateException("Outbox requiere transacción de negocio");
  db.update("INSERT INTO event_outbox(id,topic,event_key,payload,rabbit_required) VALUES (?,?,?,?,?)",id,topic,key,payload,rabbit);
 }
}
