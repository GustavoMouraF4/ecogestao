package br.unisinos.ecogestao.agendamento;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.cadastro.UsuarioQuery.EnderecoResumo;
import br.unisinos.ecogestao.shared.Material;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.seguranca.UsuarioLogado;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@RestController
class AgendamentoController {

    private final AgendamentoService service;
    private final AgendamentoRepository repo;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;

    AgendamentoController(AgendamentoService service, AgendamentoRepository repo, UsuarioQuery usuarios,
                          Relogio relogio) {
        this.service = service;
        this.repo = repo;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    /** {@code janela} no formato "HH:mm-HH:mm", por exemplo "08:00-12:00". */
    record NovoAgendamento(@NotNull Long enderecoId,
                           @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                           @NotNull @Pattern(regexp = "\\d{2}:\\d{2}-\\d{2}:\\d{2}") String janela,
                           @NotEmpty Set<Material> materiais,
                           BigDecimal pesoEstimadoKg) { }

    record AgendamentoView(long id, LocalDate data, String janela, String status, List<Material> materiais,
                           BigDecimal pesoEstimadoKg, Long enderecoId, String endereco, String bairro) { }

    record HistoricoCidadao(AgendamentoView proximo, List<AgendamentoView> historico) { }

    // ---------------------------------------------------------------- cidadão

    @PostMapping("/api/cidadao/agendamentos")
    @ResponseStatus(HttpStatus.CREATED)
    AgendamentoService.Criado criar(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NovoAgendamento req) {
        String[] partes = req.janela().split("-");
        LocalTime inicio = LocalTime.parse(partes[0]);
        LocalTime fim = LocalTime.parse(partes[1]);
        return service.criar(UsuarioLogado.id(jwt), req.enderecoId(), req.data(), inicio, fim,
                EnumSet.copyOf(req.materiais()), req.pesoEstimadoKg(), false);
    }

    @GetMapping("/api/cidadao/agendamentos")
    @Transactional(readOnly = true)
    HistoricoCidadao meus(@AuthenticationPrincipal Jwt jwt) {
        List<AgendamentoView> todos = repo.findByCidadaoIdOrderByDataSolicitadaDescIdDesc(UsuarioLogado.id(jwt))
                .stream().map(this::view).toList();
        LocalDate hoje = relogio.hoje();
        AgendamentoView proximo = todos.stream()
                .filter(a -> !a.data().isBefore(hoje))
                .filter(a -> a.status().equals("PENDENTE") || a.status().equals("ROTEIRIZADO"))
                .min(Comparator.comparing(AgendamentoView::data).thenComparing(AgendamentoView::id))
                .orElse(null);
        return new HistoricoCidadao(proximo, todos);
    }

    // ---------------------------------------------------------------- cooperativa

    /** Agendamentos de uma data, visíveis à cooperativa (C2). */
    @GetMapping("/api/cooperativa/agendamentos")
    @Transactional(readOnly = true)
    List<AgendamentoView> daData(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                 LocalDate data,
                                 @RequestParam(required = false) String status) {
        LocalDate d = data != null ? data : relogio.hoje();
        List<Agendamento> lista;
        if (status == null) {
            lista = repo.findByDataSolicitadaOrderById(d);
        } else {
            Agendamento.Status st;
            try {
                st = Agendamento.Status.valueOf(status);
            } catch (IllegalArgumentException e) {
                throw ErroNegocio.invalido("status desconhecido: " + status);
            }
            lista = repo.findByDataSolicitadaAndStatusOrderById(d, st);
        }
        return lista.stream().map(this::view).toList();
    }

    private AgendamentoView view(Agendamento a) {
        EnderecoResumo e = usuarios.endereco(a.getEnderecoId()).orElse(null);
        return new AgendamentoView(a.getId(), a.getDataSolicitada(),
                a.getJanelaInicio() + "-" + a.getJanelaFim(), a.getStatus().name(),
                a.getMateriais().stream().sorted().toList(), a.getPesoEstimadoKg(), a.getEnderecoId(),
                e == null ? null : e.logradouro() + ", " + e.numero(), e == null ? null : e.bairro());
    }
}
