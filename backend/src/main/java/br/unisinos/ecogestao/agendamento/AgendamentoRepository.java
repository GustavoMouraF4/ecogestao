package br.unisinos.ecogestao.agendamento;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    List<Agendamento> findByCidadaoIdOrderByDataSolicitadaDescIdDesc(long cidadaoId);

    List<Agendamento> findByDataSolicitadaOrderById(LocalDate data);

    List<Agendamento> findByDataSolicitadaAndStatusOrderById(LocalDate data, Agendamento.Status status);

    long countByDataSolicitada(LocalDate data);
}
