package br.unisinos.ecogestao.coleta;

import br.unisinos.ecogestao.rotas.ParadaQuery;
import br.unisinos.ecogestao.rotas.ParadaQuery.ParadaInfo;
import br.unisinos.ecogestao.shared.EventPublisher;
import br.unisinos.ecogestao.shared.Material;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Registro da coleta com peso por material (C4). A única saída do módulo é o evento
 * {@link ColetaRegistrada}: este serviço não conhece gamificação nem indicadores.
 */
@Service
class ColetaService {

    private final ColetaRepository repo;
    private final ParadaQuery paradas;
    private final EventPublisher eventos;
    private final Relogio relogio;

    ColetaService(ColetaRepository repo, ParadaQuery paradas, EventPublisher eventos, Relogio relogio) {
        this.repo = repo;
        this.paradas = paradas;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    record ItemPesado(Material material, BigDecimal pesoKg) { }

    record Registrada(long coletaId, long paradaId, BigDecimal pesoTotalKg, UUID eventoId) { }

    @Transactional
    Registrada registrar(long cooperativaId, long paradaId, List<ItemPesado> itens) {
        ParadaInfo p = paradas.parada(paradaId)
                .orElseThrow(() -> ErroNegocio.naoEncontrado("parada não encontrada"));
        if (p.cooperativaId() != cooperativaId) {
            throw ErroNegocio.proibido("a parada pertence a outra cooperativa");
        }
        if (!"PENDENTE".equals(p.status()) || repo.existsByParadaId(paradaId)) {
            throw ErroNegocio.conflito("a coleta desta parada já foi registrada");
        }
        if (itens == null || itens.isEmpty()) {
            throw ErroNegocio.invalido("informe ao menos um material pesado");
        }
        Set<Material> vistos = EnumSet.noneOf(Material.class);
        for (ItemPesado i : itens) {
            if (i.material() == null || i.pesoKg() == null || i.pesoKg().signum() <= 0) {
                throw ErroNegocio.invalido("cada item precisa de material e peso positivo");
            }
            if (!vistos.add(i.material())) {
                throw ErroNegocio.invalido("material repetido: " + i.material());
            }
        }
        List<Coleta.Item> its = itens.stream()
                .map(i -> new Coleta.Item(i.material(), i.pesoKg().setScale(2, RoundingMode.HALF_UP)))
                .toList();
        Coleta c = repo.save(new Coleta(paradaId, cooperativaId, relogio.agora(), its));

        ColetaRegistrada evento = new ColetaRegistrada(UUID.randomUUID(), c.getRegistradaEm(), c.getId(), paradaId,
                p.agendamentoId(), p.cidadaoId(), cooperativaId, p.bairro(),
                c.getItens().stream()
                        .map(i -> new ColetaRegistrada.Item(i.getMaterial().name(), i.getPesoKg())).toList(),
                c.getPesoTotalKg());
        eventos.publish(evento);
        return new Registrada(c.getId(), paradaId, c.getPesoTotalKg(), evento.eventoId());
    }
}
