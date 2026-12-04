package br.unisinos.ecogestao.shared;

/**
 * Abstração de publicação de eventos (SPEC, seção 4.1). Os módulos publicam contra esta interface.
 * A implementação do MVP é in-process; uma implementação Kafka pode substituí-la sem alterar
 * produtores nem consumidores.
 */
public interface EventPublisher {

    void publish(DomainEvent evento);
}
