package br.unisinos.ecogestao.agendamento;

import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import br.unisinos.ecogestao.shared.eventos.RotaGerada;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/** Consumidores do módulo de agendamento. */
@Component
class AgendamentoEventos {

    private final AgendamentoRepository repo;

    AgendamentoEventos(AgendamentoRepository repo) {
        this.repo = repo;
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void aoGerarRota(RotaGerada e) {
        repo.findAllById(e.agendamentoIds()).forEach(a -> a.marcar(Agendamento.Status.ROTEIRIZADO));
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void aoRegistrarColeta(ColetaRegistrada e) {
        repo.findById(e.agendamentoId()).ifPresent(a -> a.marcar(Agendamento.Status.ATENDIDO));
    }
}
