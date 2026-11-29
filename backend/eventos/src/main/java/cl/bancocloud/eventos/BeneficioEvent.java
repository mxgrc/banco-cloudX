package cl.bancocloud.eventos;
import java.time.Instant;
import java.util.UUID;
import java.math.BigDecimal;
import jakarta.validation.constraints.*;
public record BeneficioEvent(@NotNull UUID eventId, @Min(1) @Max(1) int schemaVersion,
 @NotNull UUID beneficioId, @NotNull Instant occurredAt,
 @NotBlank @Pattern(regexp="CREADO|ACTUALIZADO") String tipo,
 @NotBlank @Size(max=150) String nombre,
 @NotNull @DecimalMin(value="0",inclusive=false) @DecimalMax("100") BigDecimal descuento,
 boolean disponible) {}
