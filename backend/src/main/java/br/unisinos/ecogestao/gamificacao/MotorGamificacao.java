package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.shared.EventPublisher;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import br.unisinos.ecogestao.shared.eventos.PontosCreditados;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Aplica as regras de gamificação a uma coleta registrada. Só é acionado pelo consumidor do evento
 * {@link ColetaRegistrada}: não existe caminho em que o módulo de coleta chame este código.
 */
@Component
class MotorGamificacao {

    private static final Logger log = LoggerFactory.getLogger(MotorGamificacao.class);

    private final GamificacaoDao dao;
    private final EventPublisher eventos;
    private final Relogio relogio;

    MotorGamificacao(GamificacaoDao dao, EventPublisher eventos, Relogio relogio) {
        this.dao = dao;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    /** Deve rodar dentro de uma transação. Devolve false se o evento já tinha sido processado. */
    boolean processar(ColetaRegistrada e) {
        if (!dao.registrarEvento(e.eventoId())) {
            log.info("evento {} já processado; nenhum ponto creditado", e.eventoId());
            return false;
        }
        long cid = e.cidadaoId();
        Instant agora = e.ocorridoEm();
        dao.garantirSaldo(cid);
        GamificacaoDao.Saldo s = dao.saldo(cid, true).orElseThrow();

        BigDecimal kg = e.pesoTotalKg();
        int pontos = Regras.pontosDaColeta(kg);
        int ofensiva = novaOfensiva(s.ofensivaDias(), s.ultimaAtividade(), agora);

        // ranking do bairro, por kg no mês
        dao.somarRanking(cid, relogio.mesRef(agora), e.bairro(), kg);

        // missões da semana
        LocalDate semana = relogio.data(agora).with(java.time.temporal.TemporalAdjusters
                .previousOrSame(java.time.DayOfWeek.MONDAY));
        dao.garantirMissoes(semana);
        int bonus = 0;
        for (GamificacaoDao.Missao m : dao.missoes(semana)) {
            GamificacaoDao.Progresso atual = dao.progresso(cid, m.id())
                    .orElse(new GamificacaoDao.Progresso(m.id(), BigDecimal.ZERO, null));
            if (atual.concluidaEm() != null) {
                // já concluída: só registra os materiais (alimenta a conquista de separação completa)
                if ("MATERIAIS_DISTINTOS".equals(m.tipo())) {
                    e.itens().forEach(i -> dao.registrarMaterial(cid, m.id(), i.material()));
                }
                continue;
            }
            BigDecimal progresso = atual.progresso();
            switch (m.tipo()) {
                case "MATERIAIS_DISTINTOS" -> {
                    e.itens().forEach(i -> dao.registrarMaterial(cid, m.id(), i.material()));
                    progresso = BigDecimal.valueOf(dao.materiaisNaMissao(cid, m.id()));
                }
                case "KG_ENTREGUES" -> progresso = progresso.add(kg);
                default -> { continue; }
            }
            Instant concluida = null;
            if (progresso.compareTo(m.meta()) >= 0) {
                progresso = m.meta();
                concluida = agora;
                bonus += m.recompensa();
            }
            dao.salvarProgresso(cid, m.id(), progresso, concluida);
        }

        int total = s.pontos() + pontos + bonus;
        GamificacaoDao.Saldo novo = new GamificacaoDao.Saldo(cid, total, s.pontosResgatados(), Regras.nivel(total),
                s.kgAcumulado().add(kg), s.coletas() + 1, ofensiva, agora);
        dao.salvar(novo);
        avaliarConquistas(novo, agora);

        eventos.publish(new PontosCreditados(UUID.randomUUID(), relogio.agora(), cid, pontos + bonus, total,
                e.eventoId()));
        return true;
    }

    /** Dias consecutivos com atividade; após 48 h sem atividade, recomeça em 1. */
    int novaOfensiva(int atual, Instant ultima, Instant agora) {
        if (ultima == null) {
            return 1;
        }
        if (relogio.data(ultima).equals(relogio.data(agora))) {
            return Math.max(atual, 1);
        }
        if (Duration.between(ultima, agora).compareTo(Regras.JANELA_OFENSIVA) <= 0) {
            return atual + 1;
        }
        return 1;
    }

    private void avaliarConquistas(GamificacaoDao.Saldo s, Instant agora) {
        long cid = s.cidadaoId();
        if (s.coletas() >= 1) dao.conceder(cid, "PRIMEIRA_COLETA", agora);
        if (s.coletas() >= 5) dao.conceder(cid, "CINCO_COLETAS", agora);
        if (s.coletas() >= 10) dao.conceder(cid, "DEZ_COLETAS", agora);
        if (s.kgAcumulado().compareTo(BigDecimal.valueOf(50)) >= 0) dao.conceder(cid, "50_KG", agora);
        if (s.kgAcumulado().compareTo(BigDecimal.valueOf(100)) >= 0) dao.conceder(cid, "100_KG", agora);
        if (s.ofensivaDias() >= 7) dao.conceder(cid, "OFENSIVA_7", agora);
        if (s.ofensivaDias() >= 10) dao.conceder(cid, "OFENSIVA_10", agora);
        if (s.ofensivaDias() >= 30) dao.conceder(cid, "OFENSIVA_30", agora);
        if (dao.materiaisDistintosHistorico(cid) >= 4) dao.conceder(cid, "QUATRO_MATERIAIS", agora);
        if (dao.missoesConcluidas(cid) >= 1) dao.conceder(cid, "PRIMEIRA_MISSAO", agora);
        // BAIRRO_CAMPEAO depende do fechamento do mês, que não é executado no MVP (ver README).
    }
}
