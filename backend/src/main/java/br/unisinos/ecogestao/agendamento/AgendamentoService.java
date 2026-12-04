package br.unisinos.ecogestao.agendamento;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.cadastro.UsuarioQuery.EnderecoResumo;
import br.unisinos.ecogestao.shared.EventPublisher;
import br.unisinos.ecogestao.shared.Material;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.eventos.AgendamentoCriado;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@Service
public class AgendamentoService {

    private final AgendamentoRepository repo;
    private final UsuarioQuery usuarios;
    private final EventPublisher eventos;
    private final Relogio relogio;

    AgendamentoService(AgendamentoRepository repo, UsuarioQuery usuarios, EventPublisher eventos, Relogio relogio) {
        this.repo = repo;
        this.usuarios = usuarios;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    public record Criado(long id, LocalDate data, String status) { }

    /**
     * Cria um agendamento e publica {@link AgendamentoCriado}. O endereço precisa pertencer ao cidadão.
     * {@code permitirPassado} existe só para a carga de demonstração.
     */
    @Transactional
    public Criado criar(long cidadaoId, long enderecoId, LocalDate data, LocalTime inicio, LocalTime fim,
                        Set<Material> materiais, BigDecimal pesoEstimadoKg, boolean permitirPassado) {
        if (materiais == null || materiais.isEmpty()) {
            throw ErroNegocio.invalido("informe ao menos um material");
        }
        if (!fim.isAfter(inicio)) {
            throw ErroNegocio.invalido("janela inválida: fim deve ser depois do início");
        }
        if (!permitirPassado && data.isBefore(relogio.hoje())) {
            throw ErroNegocio.invalido("a data da coleta não pode estar no passado");
        }
        EnderecoResumo end = usuarios.endereco(enderecoId)
                .filter(e -> e.usuarioId() == cidadaoId)
                .orElseThrow(() -> ErroNegocio.naoEncontrado("endereço não encontrado para este cidadão"));

        Agendamento a = repo.save(new Agendamento(cidadaoId, enderecoId, data, inicio, fim, materiais,
                pesoEstimadoKg, relogio.agora()));

        List<String> mats = a.getMateriais().stream().sorted().map(Enum::name).toList();
        eventos.publish(new AgendamentoCriado(UUID.randomUUID(), relogio.agora(), a.getId(), cidadaoId, data,
                inicio, fim, end.bairro(), end.logradouro(), end.numero(), end.lat(), end.lon(), mats,
                pesoEstimadoKg));
        return new Criado(a.getId(), data, a.getStatus().name());
    }
}
