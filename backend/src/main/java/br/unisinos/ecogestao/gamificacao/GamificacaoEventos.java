package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Consumidor de {@link ColetaRegistrada}. O registro do eventoId em {@code evento_processado} e o
 * crédito acontecem na mesma transação: reprocessar o mesmo evento não credita de novo.
 */
@Component
class GamificacaoEventos {

    private final MotorGamificacao motor;

    GamificacaoEventos(MotorGamificacao motor) {
        this.motor = motor;
    }

    @TransactionalEventListener(fallbackExecution = true)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    void aoRegistrarColeta(ColetaRegistrada e) {
        motor.processar(e);
    }
}
