package br.unisinos.ecogestao;

import org.junit.jupiter.api.Test;
import org.springframework.modulith.core.ApplicationModules;
import org.springframework.modulith.docs.Documenter;

/**
 * Impõe os limites entre os contextos delimitados (SPEC, seção 4): nenhum módulo usa tipos internos
 * de outro e não há dependência cíclica. Gera também a documentação dos módulos em target/spring-modulith-docs.
 */
class ModularidadeTest {

    private final ApplicationModules modulos = ApplicationModules.of(EcogestaoApplication.class);

    @Test
    void limitesEntreModulosSaoRespeitados() {
        modulos.forEach(System.out::println);
        modulos.verify();
    }

    @Test
    void documentaOsModulos() {
        new Documenter(modulos).writeModulesAsPlantUml().writeIndividualModulesAsPlantUml();
    }
}
