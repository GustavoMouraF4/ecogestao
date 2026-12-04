package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.List;

@Service
class RecompensaService {

    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private final SecureRandom aleatorio = new SecureRandom();

    private final GamificacaoDao dao;
    private final Relogio relogio;

    RecompensaService(GamificacaoDao dao, Relogio relogio) {
        this.dao = dao;
        this.relogio = relogio;
    }

    record RecompensaView(long id, String titulo, String descricao, int custoPontos, String parceiro,
                          boolean disponivel) { }

    record Catalogo(int pontosDisponiveis, List<RecompensaView> recompensas) { }

    record Resgate(long resgateId, String codigo, String recompensa, int custoPontos, int pontosDisponiveis,
                   Instant resgatadoEm) { }

    @Transactional(readOnly = true)
    Catalogo catalogo(long cidadaoId) {
        int disp = dao.saldo(cidadaoId, false).map(s -> s.pontos() - s.pontosResgatados()).orElse(0);
        return new Catalogo(disp, dao.recompensas().stream()
                .map(r -> new RecompensaView(r.id(), r.titulo(), r.descricao(), r.custo(), r.parceiro(),
                        r.custo() <= disp))
                .toList());
    }

    @Transactional
    Resgate resgatar(long cidadaoId, long recompensaId) {
        GamificacaoDao.Recompensa r = dao.recompensa(recompensaId)
                .orElseThrow(() -> ErroNegocio.naoEncontrado("recompensa não encontrada"));
        dao.garantirSaldo(cidadaoId);
        GamificacaoDao.Saldo s = dao.saldo(cidadaoId, true).orElseThrow();
        int disp = s.pontos() - s.pontosResgatados();
        if (disp < r.custo()) {
            throw ErroNegocio.invalido("pontos insuficientes: disponíveis " + disp + ", necessários " + r.custo());
        }
        Instant agora = relogio.agora();
        String codigo = gerarCodigo();
        long id = dao.registrarResgate(cidadaoId, recompensaId, agora, codigo);
        dao.salvar(new GamificacaoDao.Saldo(cidadaoId, s.pontos(), s.pontosResgatados() + r.custo(), s.nivel(),
                s.kgAcumulado(), s.coletas(), s.ofensivaDias(), s.ultimaAtividade()));
        dao.conceder(cidadaoId, "PRIMEIRO_RESGATE", agora);
        return new Resgate(id, codigo, r.titulo(), r.custo(), disp - r.custo(), agora);
    }

    private String gerarCodigo() {
        StringBuilder sb = new StringBuilder("ECO-");
        for (int i = 0; i < 8; i++) {
            sb.append(ALFABETO.charAt(aleatorio.nextInt(ALFABETO.length())));
        }
        return sb.toString();
    }
}
