package br.unisinos.ecogestao.rotas;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional(readOnly = true)
class ParadaQueryImpl implements ParadaQuery {

    private final RotasDao dao;

    ParadaQueryImpl(RotasDao dao) {
        this.dao = dao;
    }

    @Override
    public Optional<ParadaInfo> parada(long paradaId) {
        return dao.parada(paradaId).flatMap(p -> dao.cooperativaDaRota(p.rotaId()).map(coop ->
                new ParadaInfo(p.id(), p.rotaId(), p.agendamentoId(), p.cidadaoId(), coop, p.bairro(), p.status())));
    }
}
