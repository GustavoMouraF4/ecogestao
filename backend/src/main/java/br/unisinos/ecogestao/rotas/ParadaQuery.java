package br.unisinos.ecogestao.rotas;

import java.util.Optional;

/** Porta pública do módulo de rotas, usada pelo módulo de coleta para validar a parada. */
public interface ParadaQuery {

    record ParadaInfo(long paradaId, long rotaId, long agendamentoId, long cidadaoId, long cooperativaId,
                      String bairro, String status) { }

    Optional<ParadaInfo> parada(long paradaId);
}
