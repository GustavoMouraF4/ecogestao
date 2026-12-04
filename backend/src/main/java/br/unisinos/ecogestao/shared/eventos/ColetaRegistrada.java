package br.unisinos.ecogestao.shared.eventos;

import br.unisinos.ecogestao.shared.DomainEvent;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Publicado por coleta. Consumido por gamificação (pontos, ofensiva, missões, conquistas),
 * indicadores (massa, cobertura), agendamento (ATENDIDO) e rotas (parada COLETADO).
 * Carrega tudo que os consumidores precisam, para que nenhum leia tabelas da coleta.
 */
public record ColetaRegistrada(
        UUID eventoId,
        Instant ocorridoEm,
        long coletaId,
        long paradaId,
        long agendamentoId,
        long cidadaoId,
        long cooperativaId,
        String bairro,
        List<Item> itens,
        BigDecimal pesoTotalKg) implements DomainEvent {

    public record Item(String material, BigDecimal pesoKg) { }
}
