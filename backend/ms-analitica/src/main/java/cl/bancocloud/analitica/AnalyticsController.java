package cl.bancocloud.analitica;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequestMapping("/api/analitica") @PreAuthorize("hasRole('ADMIN')")
public class AnalyticsController {
 private final AnalyticsService service;
 public AnalyticsController(AnalyticsService service) { this.service=service; }
 @GetMapping public Map<String,Object> summary() { return service.summary(); }
}
