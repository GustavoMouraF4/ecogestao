package br.unisinos.ecogestao.indicadores;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Papel;
import br.unisinos.ecogestao.shared.Relogio;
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
import java.math.RoundingMode;
import java.time.LocalDate;

/**
 * Histórico SINTÉTICO de demonstração para o painel da prefeitura: o mês corrente e os cinco
 * anteriores, nos valores dos mockups (38,4 t no mês; 72/64/51 % de participação; custo/t caindo
 * de R$ 556 para R$ 412). Não são dados medidos: servem para o painel ter contexto na gravação.
 * As coletas registradas no sistema somam-se a este histórico pelos eventos.
 */
@Component
@Profile("demo")
@Order(Demo.ORDEM_INDICADORES)
class IndicadoresDemoSeed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(IndicadoresDemoSeed.class);

    /** Custo/t (R$) e massa (t) dos últimos seis meses, do mais antigo ao corrente. */
    private static final double[] CUSTO_T = {556, 534, 512, 473, 450, 412};
    private static final double[] MASSA_T = {28.0, 29.5, 31.0, 32.6, 34.3, 38.4};
    /** Participação de cada cooperativa na massa e nas coletas. */
    private static final double[] FATIA = {18.1 / 38.4, 11.7 / 38.4, 8.6 / 38.4};
    private static final int[] COLETAS_MES = {284, 196, 142};

    private final IndicadoresDao dao;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;
    private final BigDecimal custoKm;

    IndicadoresDemoSeed(IndicadoresDao dao, UsuarioQuery usuarios, Relogio relogio,
                        @org.springframework.beans.factory.annotation.Value("${ecogestao.indicadores.custo-km-reais}")
                        BigDecimal custoKm) {
        this.dao = dao;
        this.usuarios = usuarios;
        this.relogio = relogio;
        this.custoKm = custoKm;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (!dao.vazio()) {
            log.info("carga de demonstração de indicadores já aplicada");
            return;
        }
        LocalDate mes = relogio.mesRef();
        long[] coops = {
                usuarios.porEmail(Demo.EMAIL_COOPERATIVA).orElseThrow().id(),
                usuarios.porEmail(Demo.EMAIL_COOP_VIDA_NOVA).orElseThrow().id(),
                usuarios.porEmail(Demo.EMAIL_COOP_RECICLAR_UNIDOS).orElseThrow().id()};

        for (int m = 0; m < 6; m++) {
            LocalDate ref = mes.minusMonths(5 - m);
            double massaKg = MASSA_T[m] * 1000;
            double kmTotal = CUSTO_T[m] * MASSA_T[m] / custoKm.doubleValue();
            double escala = MASSA_T[m] / 38.4;
            for (int c = 0; c < 3; c++) {
                dao.somarCooperativa(coops[c], ref, (int) Math.round(COLETAS_MES[c] * escala),
                        bd(massaKg * FATIA[c]), bd(kmTotal * FATIA[c]));
            }
            // bairros: 16,2 / 12,9 / 9,3 t no mês corrente, proporcionais nos anteriores
            dao.definirBairro("Centro", ref, bd(16200 * escala), (int) Math.round(3024 * escala), 4200);
            dao.definirBairro("Campina", ref, bd(12900 * escala), (int) Math.round(2432 * escala), 3800);
            dao.definirBairro("Scharlau", ref, bd(9300 * escala), (int) Math.round(1581 * escala), 3100);
            dao.definirBairro("Rio Branco", ref, BigDecimal.ZERO, 0, 2900);
            dao.definirBairro("Feitoria", ref, BigDecimal.ZERO, 0, 5200);
        }
        // composição por material do mês corrente (base do CSV CONSEMA)
        String[] mats = {"PAPEL", "PLASTICO", "VIDRO", "METAL"};
        double[] frac = {0.38, 0.27, 0.20, 0.15};
        double[][] bairros = {{16200}, {12900}, {9300}};
        String[] nomes = {"Centro", "Campina", "Scharlau"};
        for (int b = 0; b < nomes.length; b++) {
            for (int k = 0; k < mats.length; k++) {
                dao.somarMaterial(nomes[b], mes, mats[k], bd(bairros[b][0] * frac[k]));
            }
        }
        // cidadãos cadastrados contam como ativos no mês corrente
        usuarios.idsPorPapel(Papel.CIDADAO).forEach(id -> dao.marcarAtivo(id, mes));
        log.info("carga de demonstração de indicadores aplicada (histórico sintético de 6 meses)");
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(2, RoundingMode.HALF_UP);
    }
}
