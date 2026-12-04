package br.unisinos.ecogestao.rotas;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.demo.BaseSintetica;
import br.unisinos.ecogestao.shared.demo.Demo;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Os dois veículos da base sintética, da cooperativa de demonstração. */
@Component
@Profile("demo")
@Order(Demo.ORDEM_ROTAS)
class RotasDemoSeed implements ApplicationRunner {

    private final RotasDao dao;
    private final UsuarioQuery usuarios;

    RotasDemoSeed(RotasDao dao, UsuarioQuery usuarios) {
        this.dao = dao;
        this.usuarios = usuarios;
    }

    @Override
    public void run(ApplicationArguments args) {
        long coop = usuarios.porEmail(Demo.EMAIL_COOPERATIVA).orElseThrow().id();
        BaseSintetica.carregar().veiculos().forEach(v -> dao.inserirVeiculo(coop, v.placa(), v.capacidadeKg()));
    }
}
