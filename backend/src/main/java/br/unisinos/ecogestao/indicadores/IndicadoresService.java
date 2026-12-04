package br.unisinos.ecogestao.indicadores;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Relogio;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Indicadores da prefeitura. Cache em memória (SPEC, seção 2: no lugar do Redis), invalidado pelos
 * consumidores de eventos. Nenhuma métrica de desempenho é medida ou exposta.
 */
@Service
class IndicadoresService {

    static final String CACHE = "indicadores";

    private final IndicadoresDao dao;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;
    private final BigDecimal custoKm;

    IndicadoresService(IndicadoresDao dao, UsuarioQuery usuarios, Relogio relogio,
                       @Value("${ecogestao.indicadores.custo-km-reais}") BigDecimal custoKm) {
        this.dao = dao;
        this.usuarios = usuarios;
        this.relogio = relogio;
        this.custoKm = custoKm;
    }

    record CustoMes(LocalDate mes, BigDecimal custoPorTonelada) { }

    record Painel(LocalDate mesRef, BigDecimal massaKg, Double variacaoMassaPct, Double coberturaPct,
                  int bairrosAtendidos, BigDecimal custoPorTonelada, Double variacaoCustoPct, int cidadaosAtivos,
                  int coletas, BigDecimal massaHojeKg, int coletasHoje, BigDecimal custoKmReferencia,
                  List<CustoMes> historicoCusto) { }

    record BairroView(String bairro, BigDecimal massaKg, int domiciliosAtendidos, int domiciliosTotal,
                      Double participacaoPct, boolean atendido) { }

    record CooperativaView(long cooperativaId, String nome, int coletas, BigDecimal massaKg) { }

    @Cacheable(cacheNames = CACHE, key = "'painel:' + #mes")
    @Transactional(readOnly = true)
    public Painel painel(LocalDate mes) {
        List<IndicadoresDao.Bairro> bairros = dao.bairros(mes);
        BigDecimal massa = bairros.stream().map(IndicadoresDao.Bairro::massaKg).reduce(BigDecimal.ZERO, BigDecimal::add);
        List<IndicadoresDao.Bairro> atendidos = bairros.stream().filter(b -> b.massaKg().signum() > 0).toList();
        int dAt = atendidos.stream().mapToInt(IndicadoresDao.Bairro::atendidos).sum();
        int dTot = atendidos.stream().mapToInt(IndicadoresDao.Bairro::total).sum();
        Double cobertura = dTot == 0 ? null : 100.0 * dAt / dTot;

        List<CustoMes> historico = new ArrayList<>();
        BigDecimal custoAtual = null;
        BigDecimal custoAnterior = null;
        BigDecimal massaAnterior = null;
        for (IndicadoresDao.Mensal m : dao.mensal(mes.minusMonths(5), mes)) {
            BigDecimal c = custoPorTonelada(m.km(), m.massaKg());
            historico.add(new CustoMes(m.mes(), c));
            if (m.mes().equals(mes)) {
                custoAtual = c;
            }
            if (m.mes().equals(mes.minusMonths(1))) {
                custoAnterior = c;
                massaAnterior = m.massaKg();
            }
        }
        int coletas = dao.cooperativas(mes).stream().mapToInt(IndicadoresDao.Cooperativa::coletas).sum();
        IndicadoresDao.Dia hoje = dao.dia(relogio.hoje());
        return new Painel(mes, massa, variacao(massa, massaAnterior), cobertura, atendidos.size(), custoAtual,
                variacao(custoAtual, custoAnterior), dao.cidadaosAtivos(mes), coletas, hoje.massaKg(),
                hoje.coletas(), custoKm, historico);
    }

    @Cacheable(cacheNames = CACHE, key = "'bairros:' + #mes")
    @Transactional(readOnly = true)
    public List<BairroView> bairros(LocalDate mes) {
        return dao.bairros(mes).stream()
                .map(b -> new BairroView(b.bairro(), b.massaKg(), b.atendidos(), b.total(),
                        b.total() == 0 ? null : 100.0 * b.atendidos() / b.total(), b.massaKg().signum() > 0))
                .toList();
    }

    @Cacheable(cacheNames = CACHE, key = "'cooperativas:' + #mes")
    @Transactional(readOnly = true)
    public List<CooperativaView> cooperativas(LocalDate mes) {
        List<IndicadoresDao.Cooperativa> lista = dao.cooperativas(mes);
        Map<Long, String> nomes = usuarios.nomes(lista.stream().map(IndicadoresDao.Cooperativa::cooperativaId).toList());
        return lista.stream()
                .map(c -> new CooperativaView(c.cooperativaId(), nomes.getOrDefault(c.cooperativaId(), "—"),
                        c.coletas(), c.massaKg()))
                .toList();
    }

    /** Relatório de massa recuperada por bairro e material (base para o relatório ao CONSEMA). */
    @Transactional(readOnly = true)
    public String relatorioConsema(LocalDate mes) {
        StringBuilder sb = new StringBuilder("mes_referencia;bairro;material;massa_kg\n");
        BigDecimal total = BigDecimal.ZERO;
        for (IndicadoresDao.LinhaMaterial l : dao.materiais(mes)) {
            sb.append(mes).append(';').append(l.bairro()).append(';').append(l.material()).append(';')
                    .append(l.massaKg().setScale(2, RoundingMode.HALF_UP).toPlainString()).append('\n');
            total = total.add(l.massaKg());
        }
        sb.append(mes).append(";TOTAL;;").append(total.setScale(2, RoundingMode.HALF_UP).toPlainString()).append('\n');
        return sb.toString();
    }

    LocalDate mesCorrente() {
        return relogio.mesRef();
    }

    private BigDecimal custoPorTonelada(BigDecimal km, BigDecimal massaKg) {
        if (massaKg == null || massaKg.signum() <= 0 || km == null || km.signum() <= 0) {
            return null;
        }
        BigDecimal toneladas = massaKg.divide(BigDecimal.valueOf(1000), 6, RoundingMode.HALF_UP);
        return km.multiply(custoKm).divide(toneladas, 2, RoundingMode.HALF_UP);
    }

    private static Double variacao(BigDecimal atual, BigDecimal anterior) {
        if (atual == null || anterior == null || anterior.signum() == 0) {
            return null;
        }
        return atual.subtract(anterior).doubleValue() / anterior.doubleValue() * 100.0;
    }
}
