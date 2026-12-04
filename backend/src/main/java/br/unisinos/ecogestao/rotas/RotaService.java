package br.unisinos.ecogestao.rotas;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.cadastro.UsuarioQuery.EnderecoResumo;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Condicao;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Coordenada;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Ponto;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Resultado;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.RotaVeiculo;
import br.unisinos.ecogestao.shared.EventPublisher;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.eventos.RotaGerada;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
class RotaService {

    private final RotasDao dao;
    private final UsuarioQuery usuarios;
    private final EventPublisher eventos;
    private final Relogio relogio;

    RotaService(RotasDao dao, UsuarioQuery usuarios, EventPublisher eventos, Relogio relogio) {
        this.dao = dao;
        this.usuarios = usuarios;
        this.eventos = eventos;
        this.relogio = relogio;
    }

    // ---------------------------------------------------------------- views

    record Deposito(String nome, double lat, double lon) { }

    record ParadaView(long paradaId, int ordem, long agendamentoId, String endereco, String bairro,
                      List<String> materiais, BigDecimal pesoEstimadoKg, double lat, double lon, String status) { }

    record RotaView(long rotaId, long veiculoId, String placa, int numeroVeiculo, double distanciaKm,
                    String status, List<ParadaView> paradas, List<double[]> geometria) { }

    record RotaDoDia(LocalDate data, Deposito deposito, int pendentes, int totalParadas, int coletadas,
                     int veiculos, double distanciaTotalKm, List<RotaView> rotas) { }

    record Comparativo(int pontos, int veiculos, double ordemAgendamentoKm, double varreduraKm,
                       double otimizadaKm, double reducaoVsAgendamentoPct, double reducaoVsVarreduraPct) { }

    // ---------------------------------------------------------------- comandos

    /**
     * Roteiriza os agendamentos pendentes da data com a condição OTIMIZADA (SPEC, seção 6).
     * Idempotente: se a rota da data já existe, devolve a existente.
     */
    @Transactional
    RotaDoDia gerar(long cooperativaId, LocalDate data) {
        if (!dao.rotas(cooperativaId, data).isEmpty()) {
            return doDia(cooperativaId, data);
        }
        Coordenada deposito = deposito(cooperativaId);
        List<RotasDao.Veiculo> veiculos = dao.veiculos(cooperativaId);
        if (veiculos.isEmpty()) {
            throw ErroNegocio.invalido("a cooperativa não tem veículos cadastrados");
        }
        List<RotasDao.Pendente> pendentes = dao.pendentes(data);
        if (pendentes.isEmpty()) {
            throw ErroNegocio.invalido("não há agendamentos pendentes para " + data);
        }
        List<Ponto> pontos = pendentes.stream()
                .map(p -> new Ponto(p.agendamentoId(), p.bairro(), new Coordenada(p.lat(), p.lon())))
                .toList();

        Resultado r = Roteirizador.roteirizar(deposito, pontos, veiculos.size(), Condicao.OTIMIZADA);

        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < r.rotas().size(); i++) {
            RotaVeiculo rv = r.rotas().get(i);
            long rotaId = dao.inserirRota(cooperativaId, veiculos.get(i).id(), data, rv.distanciaKm());
            int ordem = 1;
            for (Ponto p : rv.paradas()) {
                dao.inserirParada(rotaId, p.id(), ordem++);
                ids.add(p.id());
            }
        }
        dao.marcarRoteirizados(ids);
        eventos.publish(new RotaGerada(UUID.randomUUID(), relogio.agora(), cooperativaId, data, List.copyOf(ids),
                r.distanciaTotalKm()));
        return doDia(cooperativaId, data);
    }

    // ---------------------------------------------------------------- consultas

    @Transactional(readOnly = true)
    RotaDoDia doDia(long cooperativaId, LocalDate data) {
        Coordenada dep = deposito(cooperativaId);
        String nome = usuarios.porId(cooperativaId).map(UsuarioQuery.UsuarioResumo::nome).orElse("Sede");
        List<RotaView> rotas = new ArrayList<>();
        int total = 0;
        int coletadas = 0;
        double km = 0;
        int n = 1;
        for (RotasDao.RotaRow rr : dao.rotas(cooperativaId, data)) {
            List<ParadaView> paradas = new ArrayList<>();
            List<double[]> geo = new ArrayList<>();
            geo.add(new double[]{dep.lat(), dep.lon()});
            for (RotasDao.ParadaRow p : dao.paradas(rr.id())) {
                paradas.add(new ParadaView(p.id(), p.ordem(), p.agendamentoId(), p.logradouro() + ", " + p.numero(),
                        p.bairro(), Arrays.asList(p.materiais().split(",")), p.pesoEstimadoKg(), p.lat(), p.lon(),
                        p.status()));
                geo.add(new double[]{p.lat(), p.lon()});
                if ("COLETADO".equals(p.status())) {
                    coletadas++;
                }
            }
            geo.add(new double[]{dep.lat(), dep.lon()});
            total += paradas.size();
            km += rr.distanciaKm();
            rotas.add(new RotaView(rr.id(), rr.veiculoId(), rr.placa(), n++, rr.distanciaKm(), rr.status(),
                    paradas, geo));
        }
        return new RotaDoDia(data, new Deposito(nome, dep.lat(), dep.lon()), dao.contarPendentes(data), total,
                coletadas, rotas.size(), km, rotas);
    }

    /** As três condições do Quadro 7 sobre os mesmos pontos (pendentes ou já roteirizados) da data. */
    @Transactional(readOnly = true)
    Comparativo comparativo(long cooperativaId, LocalDate data) {
        List<Ponto> pontos = new ArrayList<>();
        List<RotasDao.RotaRow> rotas = dao.rotas(cooperativaId, data);
        if (rotas.isEmpty()) {
            dao.pendentes(data).forEach(p ->
                    pontos.add(new Ponto(p.agendamentoId(), p.bairro(), new Coordenada(p.lat(), p.lon()))));
        } else {
            rotas.forEach(rr -> dao.paradas(rr.id()).forEach(p ->
                    pontos.add(new Ponto(p.agendamentoId(), p.bairro(), new Coordenada(p.lat(), p.lon())))));
        }
        if (pontos.isEmpty()) {
            throw ErroNegocio.invalido("não há pontos para comparar em " + data);
        }
        List<Ponto> ordenados = pontos.stream().sorted((a, b) -> Long.compare(a.id(), b.id())).toList();
        Coordenada dep = deposito(cooperativaId);
        int nv = dao.veiculos(cooperativaId).size();
        Map<Condicao, Double> km = new EnumMap<>(Condicao.class);
        for (Condicao c : Condicao.values()) {
            km.put(c, Roteirizador.roteirizar(dep, ordenados, nv, c).distanciaTotalKm());
        }
        double ag = km.get(Condicao.ORDEM_AGENDAMENTO);
        double va = km.get(Condicao.VARREDURA);
        double ot = km.get(Condicao.OTIMIZADA);
        return new Comparativo(ordenados.size(), nv, ag, va, ot, (ag - ot) / ag * 100, (va - ot) / va * 100);
    }

    private Coordenada deposito(long cooperativaId) {
        EnderecoResumo e = usuarios.enderecoPrincipal(cooperativaId)
                .orElseThrow(() -> ErroNegocio.invalido("a cooperativa não tem endereço de sede cadastrado"));
        return new Coordenada(e.lat(), e.lon());
    }
}
