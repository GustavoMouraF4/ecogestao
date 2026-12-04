package br.unisinos.ecogestao.rotas.roteirizacao;

import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Condicao;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Coordenada;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Ponto;
import br.unisinos.ecogestao.rotas.roteirizacao.Roteirizador.Resultado;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Reproduz o Quadro 7 do artigo sobre a base sintética (SPEC, seção 6).
 * Sem banco e sem Spring. Tolerância: ±0,2 km. Se falhar, o bug está na implementação.
 */
class RoteirizacaoQuadro7Test {

    private static final double TOL_KM = 0.2;

    private static Coordenada deposito;
    private static List<Ponto> pontos;

    @BeforeAll
    static void carregarBase() throws Exception {
        try (InputStream in = RoteirizacaoQuadro7Test.class.getResourceAsStream("/dados/ecogestao_base_sintetica.json")) {
            assertThat(in).as("base sintética no classpath").isNotNull();
            JsonNode raiz = new ObjectMapper().readTree(in);
            deposito = new Coordenada(raiz.at("/deposito/lat").asDouble(), raiz.at("/deposito/lon").asDouble());
            List<JsonNode> nos = new ArrayList<>();
            raiz.get("pontos_coleta").forEach(nos::add);
            // A ordem de agendamento é o campo ordem_agendamento, não o id do arquivo (ver README).
            nos.sort(Comparator.comparingInt(n -> n.get("ordem_agendamento").asInt()));
            pontos = nos.stream()
                    .map(n -> new Ponto(n.get("ordem_agendamento").asLong(), n.get("bairro").asText(),
                            new Coordenada(n.get("lat").asDouble(), n.get("lon").asDouble())))
                    .toList();
        }
    }

    @Test
    void geradorReproduzORandomDoPython() {
        PythonRandom r = new PythonRandom(Roteirizador.SEMENTE);
        assertThat(List.of(r.getrandbits(32), r.getrandbits(32), r.getrandbits(32)))
                .containsExactly(192058881L, 48046373L, 1279194201L);
        List<Integer> idx = new ArrayList<>();
        for (int i = 0; i < 40; i++) {
            idx.add(i);
        }
        assertThat(new PythonRandom(Roteirizador.SEMENTE).sample(idx, 2)).containsExactly(2, 0);
    }

    @Test
    void ordemDeAgendamentoProduz79_1km() {
        Resultado r = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.ORDEM_AGENDAMENTO);
        assertThat(r.distanciaTotalKm()).isCloseTo(79.1, within(TOL_KM));
    }

    @Test
    void varreduraProduz60_7km() {
        Resultado r = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.VARREDURA);
        assertThat(r.distanciaTotalKm()).isCloseTo(60.7, within(TOL_KM));
    }

    @Test
    void otimizadaProduz34_9kmCom13e27ParadasCobrindoOs40Pontos() {
        Resultado r = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.OTIMIZADA);
        assertThat(r.distanciaTotalKm()).isCloseTo(34.9, within(TOL_KM));
        assertThat(r.rotas()).hasSize(2);
        assertThat(r.rotas().get(0).paradas()).hasSize(13);
        assertThat(r.rotas().get(1).paradas()).hasSize(27);

        Set<Long> visitados = new HashSet<>();
        r.rotas().forEach(rv -> rv.paradas().forEach(p -> assertThat(visitados.add(p.id()))
                .as("ponto %d visitado uma única vez", p.id()).isTrue()));
        assertThat(visitados).hasSize(40);
    }

    @Test
    void reducoesPublicadas() {
        double ag = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.ORDEM_AGENDAMENTO).distanciaTotalKm();
        double va = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.VARREDURA).distanciaTotalKm();
        double ot = Roteirizador.roteirizar(deposito, pontos, 2, Condicao.OTIMIZADA).distanciaTotalKm();
        System.out.printf("Quadro 7 -> agendamento %.1f km | varredura %.1f km | otimizada %.1f km | "
                        + "reducao %.1f%% / %.1f%%%n",
                ag, va, ot, (ag - ot) / ag * 100, (va - ot) / va * 100);
        assertThat((ag - ot) / ag * 100).isCloseTo(55.8, within(0.1));
        assertThat((va - ot) / va * 100).isCloseTo(42.5, within(0.1));
    }
}
