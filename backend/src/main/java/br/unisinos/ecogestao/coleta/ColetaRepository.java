package br.unisinos.ecogestao.coleta;

import org.springframework.data.jpa.repository.JpaRepository;

interface ColetaRepository extends JpaRepository<Coleta, Long> {

    boolean existsByParadaId(long paradaId);
}
