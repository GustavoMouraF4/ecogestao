package br.unisinos.ecogestao.cenarios;

import br.unisinos.ecogestao.shared.EventPublisher;
import br.unisinos.ecogestao.shared.demo.Demo;
import br.unisinos.ecogestao.shared.eventos.ColetaRegistrada;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Os seis cenários de prova de conceito do artigo (SPEC, seção 10), de ponta a ponta pela API HTTP,
 * sobre PostgreSQL/PostGIS real (Testcontainers) e a carga de demonstração.
 *
 * <p>Os cenários são encadeados como no artigo: a coleta de C4 é a que gera os pontos de C5 e aparece
 * nos painéis de C6.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("demo")
@Testcontainers
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CenariosIT {

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> db = new PostgreSQLContainer<>(
            DockerImageName.parse("postgis/postgis:16-3.4").asCompatibleSubstituteFor("postgres"));

    /** Captura os eventos publicados, só para o teste poder reprocessar o mesmo evento em C5. */
    @TestConfiguration
    static class Captura {
        final List<ColetaRegistrada> coletas = new CopyOnWriteArrayList<>();

        @EventListener
        void capturar(ColetaRegistrada e) {
            coletas.add(e);
        }
    }

    @Autowired TestRestTemplate http;
    @Autowired JdbcTemplate jdbc;
    @Autowired EventPublisher publisher;
    @Autowired Captura captura;

    private final ObjectMapper json = new ObjectMapper();
    private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    private static String tokenCidadao;
    private static String tokenCooperativa;
    private static String tokenPrefeitura;
    private static long paradaDoCidadao;

    // ------------------------------------------------------------------ apoio

    private JsonNode corpo(ResponseEntity<String> r) throws Exception {
        return json.readTree(r.getBody());
    }

    private ResponseEntity<String> chamar(HttpMethod m, String url, String token, Object body) {
        HttpHeaders h = new HttpHeaders();
        h.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            h.setBearerAuth(token);
        }
        return http.exchange(url, m, new HttpEntity<>(body, h), String.class);
    }

    private String login(String email) throws Exception {
        ResponseEntity<String> r = chamar(HttpMethod.POST, "/api/auth/login", null,
                Map.of("email", email, "senha", Demo.SENHA));
        assertThat(r.getStatusCode()).isEqualTo(HttpStatus.OK);
        return corpo(r).get("token").asText();
    }

    // ------------------------------------------------------------------ C1

    @Test
    @Order(1)
    void c1_cadastroEAutenticacaoNosTresPerfis() throws Exception {
        tokenCidadao = login(Demo.EMAIL_CIDADAO);
        tokenCooperativa = login(Demo.EMAIL_COOPERATIVA);
        tokenPrefeitura = login(Demo.EMAIL_PREFEITURA);
        assertThat(Set.of(tokenCidadao, tokenCooperativa, tokenPrefeitura)).hasSize(3);

        ResponseEntity<String> reg = chamar(HttpMethod.POST, "/api/auth/registrar", null, Map.of(
                "nome", "Novo Morador", "email", "novo.morador@exemplo.dev", "senha", "segredo1",
                "endereco", Map.of("logradouro", "Rua Brasil", "numero", "100", "bairro", "Centro",
                        "lat", -29.7610, "lon", -51.1480)));
        assertThat(reg.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(corpo(reg).get("papel").asText()).isEqualTo("CIDADAO");

        // um perfil nunca acessa dados de outro: 403
        assertThat(chamar(HttpMethod.GET, "/api/prefeitura/indicadores", tokenCidadao, null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(chamar(HttpMethod.GET, "/api/cidadao/painel", tokenCooperativa, null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(chamar(HttpMethod.GET, "/api/cooperativa/rotas/hoje", tokenPrefeitura, null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(chamar(HttpMethod.GET, "/api/cooperativa/agendamentos", tokenCidadao, null).getStatusCode())
                .isEqualTo(HttpStatus.FORBIDDEN);
        // sem token: 401
        assertThat(chamar(HttpMethod.GET, "/api/cidadao/painel", null, null).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
        // senha errada: 401
        assertThat(chamar(HttpMethod.POST, "/api/auth/login", null,
                Map.of("email", Demo.EMAIL_CIDADAO, "senha", "errada")).getStatusCode())
                .isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    // ------------------------------------------------------------------ C2

    @Test
    @Order(2)
    void c2_agendamentoDeColetaPeloCidadao() throws Exception {
        LocalDate amanha = HOJE.plusDays(1);
        String[] janelas = {"08:00-12:00", "13:00-17:00", "17:00-19:00"};
        List<List<String>> materiais = List.of(List.of("PAPEL", "PLASTICO"), List.of("VIDRO"),
                List.of("METAL", "PAPEL", "VIDRO"));
        int criados = 0;
        for (int ponto = 1; ponto <= 40; ponto++) {
            String token = login(Demo.emailDoPonto(ponto));
            JsonNode enderecos = corpo(chamar(HttpMethod.GET, "/api/cidadao/enderecos", token, null));
            long enderecoId = enderecos.get(0).get("id").asLong();
            for (int k = 0; k < 3; k++) {
                ResponseEntity<String> r = chamar(HttpMethod.POST, "/api/cidadao/agendamentos", token, Map.of(
                        "enderecoId", enderecoId, "data", amanha.toString(), "janela", janelas[k],
                        "materiais", materiais.get(k)));
                assertThat(r.getStatusCode()).as(r.getBody()).isEqualTo(HttpStatus.CREATED);
                criados++;
            }
        }
        assertThat(criados).isEqualTo(120);

        // persistidos com materiais e janela, visíveis no perfil da cooperativa
        JsonNode lista = corpo(chamar(HttpMethod.GET, "/api/cooperativa/agendamentos?data=" + amanha,
                tokenCooperativa, null));
        assertThat(lista).hasSize(120);
        lista.forEach(a -> {
            assertThat(a.get("materiais").size()).isPositive();
            assertThat(a.get("janela").asText()).matches("\\d{2}:\\d{2}(:\\d{2})?-\\d{2}:\\d{2}(:\\d{2})?");
            assertThat(a.get("status").asText()).isEqualTo("PENDENTE");
        });
        Integer materiaisGravados = jdbc.queryForObject("""
                select count(*) from agendamento_material m join agendamento a on a.id = m.agendamento_id
                 where a.data_solicitada = ?""", Integer.class, amanha);
        assertThat(materiaisGravados).isEqualTo(40 * (2 + 1 + 3));

        // validação: data no passado é recusada
        JsonNode end = corpo(chamar(HttpMethod.GET, "/api/cidadao/enderecos", tokenCidadao, null));
        assertThat(chamar(HttpMethod.POST, "/api/cidadao/agendamentos", tokenCidadao, Map.of(
                "enderecoId", end.get(0).get("id").asLong(), "data", HOJE.minusDays(1).toString(),
                "janela", "08:00-12:00", "materiais", List.of("PAPEL"))).getStatusCode())
                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);
    }

    // ------------------------------------------------------------------ C3

    @Test
    @Order(3)
    void c3_geracaoDeRotaOtimizada() throws Exception {
        assertThat(corpo(chamar(HttpMethod.GET, "/api/cooperativa/agendamentos?data=" + HOJE + "&status=PENDENTE",
                tokenCooperativa, null))).hasSize(40);

        ResponseEntity<String> r = chamar(HttpMethod.POST, "/api/cooperativa/rotas/gerar", tokenCooperativa,
                Map.of("data", HOJE.toString()));
        assertThat(r.getStatusCode()).as(r.getBody()).isEqualTo(HttpStatus.OK);
        JsonNode rota = corpo(r);

        assertThat(rota.get("distanciaTotalKm").asDouble()).isCloseTo(34.9, within(0.2));
        assertThat(rota.get("totalParadas").asInt()).isEqualTo(40);
        assertThat(rota.get("veiculos").asInt()).isEqualTo(2);
        assertThat(rota.get("rotas").get(0).get("paradas")).hasSize(13);
        assertThat(rota.get("rotas").get(1).get("paradas")).hasSize(27);

        Set<Long> cobertos = new HashSet<>();
        rota.get("rotas").forEach(v -> v.get("paradas").forEach(p -> {
            assertThat(cobertos.add(p.get("agendamentoId").asLong())).isTrue();
            if (p.get("endereco").asText().equals("Rua Tiradentes, 866")) {
                paradaDoCidadao = p.get("paradaId").asLong();
            }
        }));
        assertThat(cobertos).hasSize(40);
        assertThat(paradaDoCidadao).isPositive();

        // os agendamentos passaram a ROTEIRIZADO (evento RotaGerada consumido pelo módulo de agendamento)
        assertThat(corpo(chamar(HttpMethod.GET, "/api/cooperativa/agendamentos?data=" + HOJE + "&status=ROTEIRIZADO",
                tokenCooperativa, null))).hasSize(40);

        // as três condições do Quadro 7 sobre os mesmos pontos
        JsonNode q7 = corpo(chamar(HttpMethod.GET, "/api/cooperativa/rotas/comparativo?data=" + HOJE,
                tokenCooperativa, null));
        assertThat(q7.get("ordemAgendamentoKm").asDouble()).isCloseTo(79.1, within(0.2));
        assertThat(q7.get("varreduraKm").asDouble()).isCloseTo(60.7, within(0.2));
        assertThat(q7.get("otimizadaKm").asDouble()).isCloseTo(34.9, within(0.2));

        // gerar de novo é idempotente
        assertThat(corpo(chamar(HttpMethod.POST, "/api/cooperativa/rotas/gerar", tokenCooperativa,
                Map.of("data", HOJE.toString()))).get("totalParadas").asInt()).isEqualTo(40);
    }

    // ------------------------------------------------------------------ C4

    @Test
    @Order(4)
    void c4_registroDaColetaComPesoPorMaterial() throws Exception {
        captura.coletas.clear();
        ResponseEntity<String> r = chamar(HttpMethod.POST, "/api/cooperativa/paradas/" + paradaDoCidadao + "/coletar",
                tokenCooperativa, Map.of("itens", List.of(
                        Map.of("material", "PAPEL", "pesoKg", 3.0),
                        Map.of("material", "METAL", "pesoKg", 2.5),
                        Map.of("material", "VIDRO", "pesoKg", 2.7))));
        assertThat(r.getStatusCode()).as(r.getBody()).isEqualTo(HttpStatus.CREATED);
        JsonNode reg = corpo(r);
        assertThat(reg.get("pesoTotalKg").decimalValue()).isEqualByComparingTo("8.2");

        // persistida com itens discriminados
        List<Map<String, Object>> itens = jdbc.queryForList(
                "select material, peso_kg from coleta_item where coleta_id = ? order by material",
                reg.get("coletaId").asLong());
        assertThat(itens).hasSize(3);

        // evento ColetaRegistrada publicado
        assertThat(captura.coletas).hasSize(1);
        ColetaRegistrada e = captura.coletas.get(0);
        assertThat(e.eventoId().toString()).isEqualTo(reg.get("eventoId").asText());
        assertThat(e.itens()).hasSize(3);
        assertThat(e.pesoTotalKg()).isEqualByComparingTo("8.2");
        assertThat(e.bairro()).isEqualTo("Centro");

        // a parada ficou COLETADO e não pode ser registrada de novo
        JsonNode rota = corpo(chamar(HttpMethod.GET, "/api/cooperativa/rotas/hoje", tokenCooperativa, null));
        assertThat(rota.get("coletadas").asInt()).isEqualTo(1);
        assertThat(chamar(HttpMethod.POST, "/api/cooperativa/paradas/" + paradaDoCidadao + "/coletar",
                tokenCooperativa, Map.of("itens", List.of(Map.of("material", "PAPEL", "pesoKg", 1))))
                .getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
    }

    // ------------------------------------------------------------------ C5

    @Test
    @Order(5)
    void c5_creditoDePontosPeloEventoEResgate() throws Exception {
        ColetaRegistrada evento = captura.coletas.get(0);

        // creditado pelo consumidor do evento: o eventoId está na tabela de controle da gamificação
        assertThat(jdbc.queryForObject("select count(*) from evento_processado where evento_id = ?",
                Integer.class, evento.eventoId())).isEqualTo(1);

        // 1.240 + (10 × 8,2 + 40) + 150 da missão "Entregar 10 kg" (7,2 + 8,2 ≥ 10) = 1.512
        JsonNode painel = corpo(chamar(HttpMethod.GET, "/api/cidadao/painel", tokenCidadao, null));
        assertThat(painel.get("pontos").asInt()).isEqualTo(1512);
        assertThat(painel.get("nivel").get("numero").asInt()).isEqualTo(4);
        assertThat(painel.get("ofensivaDias").asInt()).isEqualTo(13);
        assertThat(painel.get("kgAcumulado").decimalValue()).isEqualByComparingTo("92.2");
        JsonNode missaoKg = painel.get("missoes").get(1);
        assertThat(missaoKg.get("tipo").asText()).isEqualTo("KG_ENTREGUES");
        assertThat(missaoKg.get("concluida").asBoolean()).isTrue();

        // reprocessar o mesmo evento não credita de novo
        publisher.publish(evento);
        publisher.publish(evento);
        assertThat(corpo(chamar(HttpMethod.GET, "/api/cidadao/painel", tokenCidadao, null)).get("pontos").asInt())
                .isEqualTo(1512);
        assertThat(jdbc.queryForObject("select count(*) from evento_processado where evento_id = ?",
                Integer.class, evento.eventoId())).isEqualTo(1);

        // resgate
        JsonNode catalogo = corpo(chamar(HttpMethod.GET, "/api/cidadao/recompensas", tokenCidadao, null));
        JsonNode muda = catalogo.get("recompensas").get(0);
        ResponseEntity<String> r = chamar(HttpMethod.POST,
                "/api/cidadao/recompensas/" + muda.get("id").asLong() + "/resgatar", tokenCidadao, null);
        assertThat(r.getStatusCode()).as(r.getBody()).isEqualTo(HttpStatus.CREATED);
        JsonNode resgate = corpo(r);
        assertThat(resgate.get("codigo").asText()).startsWith("ECO-");
        assertThat(resgate.get("pontosDisponiveis").asInt()).isEqualTo(1512 - muda.get("custoPontos").asInt());
        assertThat(jdbc.queryForObject("select count(*) from resgate", Integer.class)).isEqualTo(1);

        JsonNode depois = corpo(chamar(HttpMethod.GET, "/api/cidadao/painel", tokenCidadao, null));
        assertThat(depois.get("pontosDisponiveis").asInt()).isEqualTo(1512 - muda.get("custoPontos").asInt());
        assertThat(depois.get("nivel").get("numero").asInt()).as("resgatar não rebaixa o nível").isEqualTo(4);
    }

    // ------------------------------------------------------------------ C6

    @Test
    @Order(6)
    void c6_paineisDosTresPerfisRefletemAsColetas() throws Exception {
        // prefeitura
        JsonNode ind = corpo(chamar(HttpMethod.GET, "/api/prefeitura/indicadores", tokenPrefeitura, null));
        assertThat(ind.get("massaHojeKg").decimalValue()).isEqualByComparingTo("8.2");
        assertThat(ind.get("coletasHoje").asInt()).isEqualTo(1);
        assertThat(ind.get("massaKg").decimalValue()).isEqualByComparingTo("38408.2");
        assertThat(ind.get("custoPorTonelada").isNull()).isFalse();

        List<String> bairros = new ArrayList<>();
        corpo(chamar(HttpMethod.GET, "/api/prefeitura/bairros", tokenPrefeitura, null)).forEach(b -> {
            bairros.add(b.get("bairro").asText());
            if (b.get("bairro").asText().equals("Centro")) {
                assertThat(b.get("massaKg").decimalValue()).isEqualByComparingTo("16208.2");
            }
        });
        assertThat(bairros).contains("Centro", "Campina", "Scharlau");

        JsonNode coops = corpo(chamar(HttpMethod.GET, "/api/prefeitura/cooperativas", tokenPrefeitura, null));
        assertThat(coops.get(0).get("nome").asText()).isEqualTo("Coop. Recicla Sinos");
        assertThat(coops.get(0).get("massaKg").decimalValue()).isEqualByComparingTo("18108.2");

        ResponseEntity<String> csv = chamar(HttpMethod.GET, "/api/prefeitura/relatorio/consema", tokenPrefeitura, null);
        assertThat(csv.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(csv.getHeaders().getContentType().toString()).startsWith("text/csv");
        assertThat(csv.getBody()).contains("mes_referencia;bairro;material;massa_kg").contains(";Centro;METAL;");

        // cooperativa
        JsonNode rota = corpo(chamar(HttpMethod.GET, "/api/cooperativa/rotas/hoje", tokenCooperativa, null));
        assertThat(rota.get("coletadas").asInt()).isEqualTo(1);

        // cidadão: só os próprios dados; o agendamento de hoje está ATENDIDO
        JsonNode ags = corpo(chamar(HttpMethod.GET, "/api/cidadao/agendamentos", tokenCidadao, null));
        assertThat(ags.get("historico")).hasSize(4); // o de hoje + os 3 de amanhã criados em C2
        List<String> deHoje = new ArrayList<>();
        ags.get("historico").forEach(a -> {
            if (a.get("data").asText().equals(HOJE.toString())) {
                deHoje.add(a.get("status").asText());
            }
        });
        assertThat(deHoje).containsExactly("ATENDIDO");
        assertThat(ags.get("proximo").get("data").asText()).isEqualTo(HOJE.plusDays(1).toString());
        JsonNode painel = corpo(chamar(HttpMethod.GET, "/api/cidadao/painel", tokenCidadao, null));
        assertThat(painel.get("ranking").get("bairro").asText()).isEqualTo("Centro");
        assertThat(painel.get("ranking").get("participantes").asInt()).isEqualTo(310);
        assertThat(painel.get("ranking").get("seuKg").decimalValue()).isEqualByComparingTo("92.2");
    }
}
