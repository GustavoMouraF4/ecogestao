package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.shared.Papel;
import br.unisinos.ecogestao.shared.demo.BaseSintetica;
import br.unisinos.ecogestao.shared.demo.Demo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/** Carga de demonstração do cadastro: os três perfis, as cooperativas e os cidadãos da base sintética. */
@Component
@Profile("demo")
@Order(Demo.ORDEM_CADASTRO)
class CadastroDemoSeed implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(CadastroDemoSeed.class);

    private final CadastroService cadastro;
    private final UsuarioRepository usuarios;
    private final PasswordEncoder encoder;

    CadastroDemoSeed(CadastroService cadastro, UsuarioRepository usuarios, PasswordEncoder encoder) {
        this.cadastro = cadastro;
        this.usuarios = usuarios;
        this.encoder = encoder;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (usuarios.existsByEmailIgnoreCase(Demo.EMAIL_COOPERATIVA)) {
            log.info("carga de demonstração do cadastro já aplicada");
            return;
        }
        BaseSintetica base = BaseSintetica.carregar();
        String hash = encoder.encode(Demo.SENHA); // um único hash para a carga em lote

        cadastro.criar("Prefeitura de São Leopoldo", Demo.EMAIL_PREFEITURA, null, hash, Papel.PREFEITURA, null, null);
        BaseSintetica.Deposito d = base.deposito();
        cadastro.criar(d.nome(), Demo.EMAIL_COOPERATIVA, null, hash, Papel.COOPERATIVA, "Centro",
                new CadastroService.NovoEndereco("Sede da cooperativa", "s/n", "Centro", d.lat(), d.lon()));
        cadastro.criar("Coop. Vida Nova", Demo.EMAIL_COOP_VIDA_NOVA, null, hash, Papel.COOPERATIVA, "Campina", null);
        cadastro.criar("Coop. Reciclar Unidos", Demo.EMAIL_COOP_RECICLAR_UNIDOS, null, hash, Papel.COOPERATIVA,
                "Scharlau", null);

        int n = 100;
        int centro = 0;
        for (BaseSintetica.Ponto p : base.pontosEmOrdemDeAgendamento()) {
            String nome = p.id() == Demo.PONTO_DO_CIDADAO ? "Camila Duarte" : Demo.nome(n++);
            cadastro.criar(nome, Demo.emailDoPonto(p.id()), null, hash, Papel.CIDADAO, p.bairro(),
                    new CadastroService.NovoEndereco(p.logradouro(), p.numero(), p.bairro(), p.lat(), p.lon()));
            if ("Centro".equals(p.bairro())) {
                centro++;
            }
        }

        // demais moradores do Centro que participam do ranking do bairro
        int extras = Demo.PARTICIPANTES_CENTRO - centro;
        for (int i = 1; i <= extras; i++) {
            String nome = switch (i) {
                case 1 -> "Marina Rocha";
                case 2 -> "Edu Teixeira";
                default -> Demo.nome(200 + i);
            };
            cadastro.criar(nome, Demo.emailMorador(i), null, hash, Papel.CIDADAO, "Centro", null);
        }
        log.info("carga de demonstração do cadastro: {} usuários", usuarios.count());
    }
}
