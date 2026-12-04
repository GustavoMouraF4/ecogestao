package br.unisinos.ecogestao.shared.demo;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Leitura de {@code docs/ecogestao_base_sintetica.json} (copiado para o classpath em {@code dados/}).
 * Os pontos são devolvidos na ordem de agendamento ({@code ordem_agendamento}), que é a ordem em que
 * a carga cria os agendamentos.
 */
public final class BaseSintetica {

    public record Deposito(String nome, double lat, double lon) { }

    public record Veiculo(int id, String placa, BigDecimal capacidadeKg) { }

    public record Ponto(int id, int ordemAgendamento, String endereco, String logradouro, String numero,
                        String bairro, double lat, double lon, List<String> materiais, BigDecimal pesoEstimadoKg) { }

    private final Deposito deposito;
    private final List<Veiculo> veiculos;
    private final List<Ponto> pontos;

    private BaseSintetica(Deposito deposito, List<Veiculo> veiculos, List<Ponto> pontos) {
        this.deposito = deposito;
        this.veiculos = veiculos;
        this.pontos = pontos;
    }

    public static BaseSintetica carregar() {
        try (InputStream in = BaseSintetica.class.getResourceAsStream("/dados/ecogestao_base_sintetica.json")) {
            if (in == null) {
                throw new IllegalStateException("base sintética ausente do classpath (dados/ecogestao_base_sintetica.json)");
            }
            JsonNode raiz = new ObjectMapper().readTree(in);
            JsonNode d = raiz.get("deposito");
            Deposito dep = new Deposito(d.get("nome").asText(), d.get("lat").asDouble(), d.get("lon").asDouble());
            List<Veiculo> vs = new ArrayList<>();
            raiz.get("veiculos").forEach(v -> vs.add(new Veiculo(v.get("id").asInt(), v.get("placa").asText(),
                    v.get("capacidade_kg").decimalValue())));
            List<Ponto> ps = new ArrayList<>();
            raiz.get("pontos_coleta").forEach(p -> {
                String endereco = p.get("endereco").asText();
                int virgula = endereco.lastIndexOf(',');
                List<String> mats = new ArrayList<>();
                p.get("materiais").forEach(m -> mats.add(m.asText()));
                ps.add(new Ponto(p.get("id").asInt(), p.get("ordem_agendamento").asInt(), endereco,
                        endereco.substring(0, virgula).trim(), endereco.substring(virgula + 1).trim(),
                        p.get("bairro").asText(), p.get("lat").asDouble(), p.get("lon").asDouble(), List.copyOf(mats),
                        p.get("peso_estimado_kg").decimalValue()));
            });
            ps.sort(Comparator.comparingInt(Ponto::ordemAgendamento));
            return new BaseSintetica(dep, List.copyOf(vs), List.copyOf(ps));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public Deposito deposito() { return deposito; }
    public List<Veiculo> veiculos() { return veiculos; }
    public List<Ponto> pontosEmOrdemDeAgendamento() { return pontos; }
}
