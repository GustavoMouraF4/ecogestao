package br.unisinos.ecogestao.shared.eventos;

import br.unisinos.ecogestao.shared.DomainEvent;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Publicado por rotas ao sequenciar os pendentes de uma data. Consumido por agendamento
 * (marca ROTEIRIZADO) e por indicadores (km planejados, base do custo por tonelada).
 */
public record RotaGerada(
        UUID eventoId,
        Instant ocorridoEm,
        long cooperativaId,
        LocalDate data,
        List<Long> agendamentoIds,
        double distanciaKm) implements DomainEvent {
}
