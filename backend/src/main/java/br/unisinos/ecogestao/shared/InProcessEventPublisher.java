package br.unisinos.ecogestao.shared;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publicação in-process sobre o barramento de eventos do Spring. Os consumidores escutam com
 * {@code @TransactionalEventListener}: o evento só é entregue depois que a transação do produtor
 * confirma, como aconteceria com um broker.
 */
@Component
class InProcessEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(InProcessEventPublisher.class);

    private final ApplicationEventPublisher delegate;

    InProcessEventPublisher(ApplicationEventPublisher delegate) {
        this.delegate = delegate;
    }

    @Override
    public void publish(DomainEvent evento) {
        log.info("evento publicado: {} {}", evento.getClass().getSimpleName(), evento.eventoId());
        delegate.publishEvent(evento);
    }
}
