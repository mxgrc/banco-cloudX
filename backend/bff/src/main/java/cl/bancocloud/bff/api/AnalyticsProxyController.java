package cl.bancocloud.bff.api;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.*;
import org.springframework.web.server.ResponseStatusException;
@RestController
public class AnalyticsProxyController {
 private final RestClient client;
 public AnalyticsProxyController(RestClient.Builder builder,HttpComponentsClientHttpRequestFactory factory,
  @Value("${banco.analitica-url:http://localhost:8085}") String url) { client=builder.clone().baseUrl(url).requestFactory(factory).build(); }
 @GetMapping("/api/analitica") @PreAuthorize("hasRole('ADMIN')")
 public JsonNode summary(@AuthenticationPrincipal Jwt jwt) {
  try { return client.get().uri("/api/analitica").headers(h->h.setBearerAuth(jwt.getTokenValue())).retrieve().body(JsonNode.class); }
  catch(RestClientException e) { throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Analítica no disponible; vuelve a intentar"); }
 }
}
