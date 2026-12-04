package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.demo.BaseSintetica;
import br.unisinos.ecogestao.shared.demo.Demo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Estado de gamificação do cidadão de demonstração, igual ao dos mockups (SPEC, seção 7):
 * 1.240 pontos (nível 3, faltam 260), 84 kg, ofensiva de 12 dias, 7 de 12 conquistas
 * (Bairro campeão bloqueada), missões 3/3 · 7,2/10 kg · 0/1 e 7º lugar entre 310 no Centro.
 *
 * <p>Os 1.240 pontos são coerentes com a regra: 10 × 84 kg + 40 × 5 coletas + 2 missões de 100.
 */
@Component
@Profile("demo")
@Order(Demo.ORDEM_GAMIFICACAO)
class GamificacaoDemoSeed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(GamificacaoDemoSeed.class);

    /** kg no mês dos seis primeiros do Centro (1º e 2º iguais aos mockups). */
    private static final List<BigDecimal> LIDERES = List.of(new BigDecimal("112"), new BigDecimal("98"),
            new BigDecimal("96"), new BigDecimal("93"), new BigDecimal("91"), new BigDecimal("88"));

    private final GamificacaoDao dao;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;

    GamificacaoDemoSeed(GamificacaoDao dao, UsuarioQuery usuarios, Relogio relogio) {
        this.dao = dao;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        long cid = usuarios.porEmail(Demo.EMAIL_CIDADAO).orElseThrow().id();
        if (dao.saldo(cid, false).isPresent()) {
            log.info("carga de demonstração da gamificação já aplicada");
            return;
        }
        Instant agora = relogio.agora();
        LocalDate hoje = relogio.hoje();
        LocalDate mes = relogio.mesRef();
        Instant ontem = hoje.minusDays(1).atTime(LocalTime.of(17, 30)).atZone(relogio.fuso()).toInstant();

        // --- saldo
        dao.garantirSaldo(cid);
        dao.salvar(new GamificacaoDao.Saldo(cid, 1240, 0, Regras.nivel(1240), new BigDecimal("84.00"), 5, 12, ontem));

        // --- missões da semana: 3/3 concluída, 7,2/10 kg, 0/1
        LocalDate semana = relogio.semanaRef();
        dao.garantirMissoes(semana);
        Instant concluida = agora.minus(2, ChronoUnit.HOURS);
        for (GamificacaoDao.Missao m : dao.missoes(semana)) {
            switch (m.tipo()) {
                case "MATERIAIS_DISTINTOS" -> {
                    List.of("PAPEL", "PLASTICO", "VIDRO").forEach(mat -> dao.registrarMaterial(cid, m.id(), mat));
                    dao.salvarProgresso(cid, m.id(), m.meta(), concluida);
                }
                case "KG_ENTREGUES" -> dao.salvarProgresso(cid, m.id(), new BigDecimal("7.2"), null);
                default -> dao.salvarProgresso(cid, m.id(), BigDecimal.ZERO, null);
            }
        }

        // --- 7 de 12 conquistas
        List.of("PRIMEIRA_COLETA", "50_KG", "OFENSIVA_10", "CINCO_COLETAS", "OFENSIVA_7", "QUATRO_MATERIAIS",
                "PRIMEIRA_MISSAO").forEach(c -> dao.conceder(cid, c, ontem));

        // --- ranking do Centro: 310 participantes, cidadão de demonstração em 7º com 84 kg
        dao.somarRanking(cid, mes, "Centro", new BigDecimal("84"));
        int moradores = 0;
        for (int i = 1; usuarios.porEmail(Demo.emailMorador(i)).isPresent(); i++) {
            long id = usuarios.porEmail(Demo.emailMorador(i)).get().id();
            BigDecimal kg = i <= LIDERES.size() ? LIDERES.get(i - 1) : BigDecimal.valueOf(4 + (i * 37L) % 72);
            dao.somarRanking(id, mes, "Centro", kg);
            moradores++;
        }
        // os demais donos de pontos da rota entram no ranking do próprio bairro com pouco volume no mês
        for (BaseSintetica.Ponto p : BaseSintetica.carregar().pontosEmOrdemDeAgendamento()) {
            if (p.id() == Demo.PONTO_DO_CIDADAO) {
                continue;
            }
            long id = usuarios.porEmail(Demo.emailDoPonto(p.id())).orElseThrow().id();
            dao.somarRanking(id, mes, p.bairro(), BigDecimal.valueOf(2 + (p.id() * 13L) % 40));
        }
        log.info("carga de demonstração da gamificação: cidadão {} + {} moradores no ranking", cid, moradores);
    }
}
