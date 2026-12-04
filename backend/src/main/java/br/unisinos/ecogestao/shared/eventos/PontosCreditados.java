package br.unisinos.ecogestao.shared.eventos;

import br.unisinos.ecogestao.shared.DomainEvent;

import java.time.Instant;
import java.util.UUID;

/** Publicado por gamificação; consumido por indicadores (cidadãos ativos no mês). */
public record PontosCreditados(
        UUID eventoId,
        Instant ocorridoEm,
        long cidadaoId,
        int pontos,
        int pontosAcumulados,
        UUID eventoOrigemId) implements DomainEvent {
}
