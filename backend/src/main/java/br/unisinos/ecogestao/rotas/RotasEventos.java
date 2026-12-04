package br.unisinos.ecogestao.rotas;

import br.unisinos.ecogestao.shared.eventos.AgendamentoCriado;
import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** Consumidores do módulo de rotas. */
@Component
class RotasEventos {

    private final RotasDao dao;

    RotasEventos(RotasDao dao) {
        this.dao = dao;
    }

    /** O agendamento entra na fila de pendentes da sua data. */
    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void aoCriarAgendamento(AgendamentoCriado e) {
        dao.enfileirar(e);
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void aoRegistrarColeta(ColetaRegistrada e) {
        dao.marcarParadaColetada(e.paradaId());
    }
}
