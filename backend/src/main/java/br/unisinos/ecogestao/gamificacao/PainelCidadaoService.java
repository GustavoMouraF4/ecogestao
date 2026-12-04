package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
class PainelCidadaoService {

    private final GamificacaoDao dao;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;

    PainelCidadaoService(GamificacaoDao dao, UsuarioQuery usuarios, Relogio relogio) {
        this.dao = dao;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    record Nivel(int numero, String titulo, int inicio, int proximo, int faltam, double progresso) { }

    record MissaoView(long id, String titulo, String tipo, BigDecimal meta, BigDecimal progresso, int recompensa,
                      boolean concluida) { }

    record ConquistaView(String codigo, String titulo, String descricao, boolean obtida, Instant obtidaEm) { }

    record LinhaRankingView(int posicao, String nome, BigDecimal kg, boolean voce) { }

    record RankingView(String bairro, Integer posicao, int participantes, BigDecimal seuKg,
                       List<LinhaRankingView> lideres) { }

    record Painel(long cidadaoId, String nome, int pontos, int pontosDisponiveis, Nivel nivel,
                  BigDecimal kgAcumulado, int coletas, int ofensivaDias, List<MissaoView> missoes,
                  int missoesConcluidas, List<ConquistaView> conquistas, int conquistasObtidas,
                  RankingView ranking) { }

    @Transactional
    Painel painel(long cidadaoId) {
        UsuarioQuery.UsuarioResumo u = usuarios.porId(cidadaoId)
                .orElseThrow(() -> ErroNegocio.naoEncontrado("cidadão não encontrado"));
        GamificacaoDao.Saldo s = dao.saldo(cidadaoId, false).orElse(new GamificacaoDao.Saldo(cidadaoId, 0, 0, 1,
                BigDecimal.ZERO, 0, 0, null));
        Instant agora = relogio.agora();

        int n = Regras.nivel(s.pontos());
        int ini = Regras.inicioDoNivel(n);
        int prox = Regras.inicioDoNivel(n + 1);
        Nivel nivel = new Nivel(n, Regras.tituloDoNivel(n), ini, prox, prox - s.pontos(),
                (double) (s.pontos() - ini) / Regras.PONTOS_POR_NIVEL);

        int ofensiva = s.ultimaAtividade() != null
                && Duration.between(s.ultimaAtividade(), agora).compareTo(Regras.JANELA_OFENSIVA) <= 0
                ? s.ofensivaDias() : 0;

        LocalDate semana = relogio.semanaRef();
        dao.garantirMissoes(semana);
        List<MissaoView> missoes = new ArrayList<>();
        for (GamificacaoDao.Missao m : dao.missoes(semana)) {
            Optional<GamificacaoDao.Progresso> p = dao.progresso(cidadaoId, m.id());
            missoes.add(new MissaoView(m.id(), m.titulo(), m.tipo(), m.meta(),
                    p.map(GamificacaoDao.Progresso::progresso).orElse(BigDecimal.ZERO), m.recompensa(),
                    p.map(x -> x.concluidaEm() != null).orElse(false)));
        }

        List<ConquistaView> conquistas = dao.conquistas(cidadaoId).stream()
                .map(c -> new ConquistaView(c.codigo(), c.titulo(), c.descricao(), c.obtidaEm() != null, c.obtidaEm()))
                .toList();

        return new Painel(cidadaoId, u.nome(), s.pontos(), s.pontos() - s.pontosResgatados(), nivel,
                s.kgAcumulado(), s.coletas(), ofensiva, missoes,
                (int) missoes.stream().filter(MissaoView::concluida).count(), conquistas,
                (int) conquistas.stream().filter(ConquistaView::obtida).count(), ranking(cidadaoId, u.bairro()));
    }

    /** Ranking por kg no mês, restrito ao bairro do cidadão. */
    private RankingView ranking(long cidadaoId, String bairroCadastro) {
        LocalDate mes = relogio.mesRef();
        String bairro = dao.bairroNoRanking(cidadaoId, mes).orElse(bairroCadastro);
        if (bairro == null) {
            return new RankingView(null, null, 0, BigDecimal.ZERO, List.of());
        }
        Optional<GamificacaoDao.LinhaRanking> minha = dao.linhaRanking(cidadaoId, mes);
        Integer posicao = minha.map(l -> dao.posicao(bairro, mes, cidadaoId, l.kg())).orElse(null);
        List<GamificacaoDao.LinhaRanking> top = dao.lideres(bairro, mes, 3);
        Map<Long, String> nomes = usuarios.nomes(top.stream().map(GamificacaoDao.LinhaRanking::cidadaoId).toList());
        List<LinhaRankingView> lideres = new ArrayList<>();
        for (int i = 0; i < top.size(); i++) {
            GamificacaoDao.LinhaRanking l = top.get(i);
            lideres.add(new LinhaRankingView(i + 1, abreviar(nomes.getOrDefault(l.cidadaoId(), "Cidadão")), l.kg(),
                    l.cidadaoId() == cidadaoId));
        }
        return new RankingView(bairro, posicao, dao.participantes(bairro, mes),
                minha.map(GamificacaoDao.LinhaRanking::kg).orElse(BigDecimal.ZERO), lideres);
    }

    /** "Marina Rocha" → "Marina R.", para expor o mínimo de dados pessoais no ranking. */
    static String abreviar(String nome) {
        String[] p = nome.trim().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }
}
