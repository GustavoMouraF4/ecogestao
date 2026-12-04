/**
 * Núcleo compartilhado: contrato de eventos de domínio, publicação de eventos, segurança (JWT e papéis)
 * e tratamento de erros. É um módulo aberto: todos os outros dependem dele e ele não depende de nenhum.
 *
 * <p>Os eventos ficam aqui (e não no módulo que os publica) para que produtor e consumidor dependam
 * apenas do contrato, sem dependência cíclica entre módulos.
 */
@org.springframework.modulith.ApplicationModule(type = org.springframework.modulith.ApplicationModule.Type.OPEN)
package br.unisinos.ecogestao.shared;
