package cl.bancocloud.inscripciones.service;
import java.time.Instant;
import java.util.UUID;
import cl.bancocloud.inscripciones.api.*;
import cl.bancocloud.inscripciones.domain.Inscripcion;
import cl.bancocloud.inscripciones.repository.InscripcionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
@Service
@Transactional
public class InscripcionService {
    private final InscripcionRepository repository;
    private final cl.bancocloud.eventos.EventPublisher events;
    public InscripcionService(InscripcionRepository repository, cl.bancocloud.eventos.EventPublisher events) { this.repository=repository; this.events=events; }
    public InscripcionDto crear(String sub, UUID id) {
        if(repository.existsByUsuarioSubAndBeneficioId(sub,id))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"El cliente ya está inscrito");
        var saved=repository.saveAndFlush(new Inscripcion(sub,id,Instant.now()));
        events.publish(new cl.bancocloud.eventos.InscripcionEvent(UUID.randomUUID(),1,saved.getId(),id,sub,saved.getFechaInscripcion()));
        return InscripcionDto.from(saved);
    }
    @Transactional(readOnly=true)
    public Pagina<InscripcionDto> propias(String sub,int pagina,int tamano) {
        return Pagina.from(repository.findByUsuarioSub(sub,Pagina.request(pagina,tamano)).map(InscripcionDto::from));
    }
}
