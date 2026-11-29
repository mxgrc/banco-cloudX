package cl.bancocloud.analitica;
import cl.bancocloud.eventos.*;
import java.util.*;
import org.springframework.stereotype.Service;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
@Service
public class AnalyticsService {
 private final JdbcTemplate db;
 public AnalyticsService(JdbcTemplate db) { this.db=db; }
 @Transactional public void benefit(BeneficioEvent e,String consumer) { record(e.eventId(),"BENEFICIO_"+e.tipo(),e.beneficioId(),consumer); }
 @Transactional public void enrollment(InscripcionEvent e,String consumer) { record(e.eventId(),"INSCRIPCION_CREADA",e.beneficioId(),consumer); }
 private void record(UUID id,String type,UUID benefit,String consumer) {
  db.update("INSERT INTO processed_events(event_id,consumer_name,event_type,beneficio_id) VALUES (?,?,?,?) ON CONFLICT (event_id,consumer_name) DO NOTHING",id.toString(),consumer,type,benefit.toString());
 }
 @Transactional public void notification(InscripcionEvent e) {
  // Bandeja persistente, no afirma haber enviado un correo externo.
  db.update("INSERT INTO notifications(event_id,inscripcion_id,usuario_sub) VALUES (?,?,?) ON CONFLICT (event_id) DO NOTHING",e.eventId().toString(),e.inscripcionId().toString(),e.usuarioSub());
 }
 public Map<String,Object> summary() {
  var counts=db.queryForList("SELECT event_type AS tipo,COUNT(*) AS total FROM processed_events WHERE consumer_name='analitica' GROUP BY event_type ORDER BY event_type");
  var ranking=db.queryForList("SELECT beneficio_id,COUNT(*) AS total FROM processed_events WHERE consumer_name='analitica' AND event_type='INSCRIPCION_CREADA' GROUP BY beneficio_id ORDER BY total DESC LIMIT 10");
  return Map.of("eventos",counts,"beneficiosMasSolicitados",ranking,"notificacionesRegistradas",db.queryForObject("SELECT COUNT(*) FROM notifications",Long.class),"eventosAuditados",db.queryForObject("SELECT COUNT(*) FROM processed_events WHERE consumer_name='auditoria'",Long.class));
 }
}
