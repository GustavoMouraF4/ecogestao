package br.unisinos.ecogestao.shared.eventos;

import br.unisinos.ecogestao.shared.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/** Publicado por agendamento; consumido por rotas (entra na fila de pendentes da data). */
public record AgendamentoCriado(
        UUID eventoId,
        Instant ocorridoEm,
        long agendamentoId,
        long cidadaoId,
        LocalDate data,
        LocalTime janelaInicio,
        LocalTime janelaFim,
        String bairro,
        String logradouro,
        String numero,
        double lat,
        double lon,
        List<String> materiais,
        BigDecimal pesoEstimadoKg) implements DomainEvent {
}
