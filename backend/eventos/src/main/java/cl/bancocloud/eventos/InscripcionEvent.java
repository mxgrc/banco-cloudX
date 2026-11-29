package cl.bancocloud.eventos;
import java.time.Instant;
import java.util.UUID;
import jakarta.validation.constraints.*;
public record InscripcionEvent(@NotNull UUID eventId, @Min(1) @Max(1) int schemaVersion,
 @NotNull UUID inscripcionId, @NotNull UUID beneficioId,
 @NotBlank @Size(max=255) String usuarioSub, @NotNull Instant occurredAt) {}
