package br.unisinos.ecogestao.agendamento;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Material;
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

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Os 40 agendamentos da base sintética, para a data de hoje, criados na ordem de agendamento da
 * simulação. Cada um passa pelo serviço e publica AgendamentoCriado, como um agendamento real.
 */
@Component
@Profile("demo")
@Order(Demo.ORDEM_AGENDAMENTO)
class AgendamentoDemoSeed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AgendamentoDemoSeed.class);

    private final AgendamentoService service;
    private final AgendamentoRepository repo;
    private final UsuarioQuery usuarios;
    private final Relogio relogio;

    AgendamentoDemoSeed(AgendamentoService service, AgendamentoRepository repo, UsuarioQuery usuarios,
                        Relogio relogio) {
        this.service = service;
        this.repo = repo;
        this.usuarios = usuarios;
        this.relogio = relogio;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (repo.count() > 0) {
            log.info("carga de demonstração de agendamentos já aplicada");
            return;
        }
        LocalDate hoje = relogio.hoje();
        int i = 0;
        for (BaseSintetica.Ponto p : BaseSintetica.carregar().pontosEmOrdemDeAgendamento()) {
            long cid = usuarios.porEmail(Demo.emailDoPonto(p.id())).orElseThrow().id();
            long end = usuarios.enderecoPrincipal(cid).orElseThrow().id();
            Set<Material> mats = p.materiais().stream().map(Material::valueOf)
                    .collect(Collectors.toCollection(() -> EnumSet.noneOf(Material.class)));
            boolean manha = i++ % 2 == 0;
            service.criar(cid, end, hoje, manha ? LocalTime.of(8, 0) : LocalTime.of(13, 0),
                    manha ? LocalTime.of(12, 0) : LocalTime.of(17, 0), mats, p.pesoEstimadoKg(), true);
        }
        log.info("carga de demonstração: {} agendamentos para {}", i, hoje);
    }
}
