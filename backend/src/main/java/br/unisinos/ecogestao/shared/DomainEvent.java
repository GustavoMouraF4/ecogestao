package br.unisinos.ecogestao.shared;

import java.time.Instant;
import java.util.UUID;

/** Todo evento de domínio carrega um identificador único, usado pelos consumidores para idempotência. */
public interface DomainEvent {

    UUID eventoId();

    Instant ocorridoEm();
}
