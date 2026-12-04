package br.unisinos.ecogestao.rotas.roteirizacao;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Roteirização exatamente como especificada na seção 6 da SPEC e implementada em
 * {@code docs/simulacao_roteirizacao.py}, que gerou o Quadro 7 do artigo.
 *
 * <ul>
 *   <li>distância: haversine (R = 6371 km) × 1,30 (fator de circuidade urbana);</li>
 *   <li>partição: k-means geográfico, k = nº de veículos, semente 20260101, até 60 iterações;</li>
 *   <li>sequenciamento otimizado: vizinho mais próximo a partir do depósito + 2-opt até não haver melhora;</li>
 *   <li>toda rota começa e termina no depósito.</li>
 * </ul>
 *
 * <p>A ordem da lista de entrada importa: ela deve ser a ordem dos agendamentos (id crescente),
 * porque é sobre essa lista que o sorteio dos centroides iniciais é feito.
 *
 * <p>Sem estado, sem Spring, sem banco: pode ser testado isoladamente.
 */
public final class Roteirizador {

    public static final long SEMENTE = 20260101L;
    public static final double FATOR_CIRCUIDADE = 1.30;
    public static final double RAIO_TERRA_KM = 6371.0;
    public static final int MAX_ITERACOES_KMEANS = 60;

    public enum Condicao { ORDEM_AGENDAMENTO, VARREDURA, OTIMIZADA }

    public record Coordenada(double lat, double lon) { }

    /** Um ponto a visitar. {@code id} é o id do agendamento (define a ordem de agendamento). */
    public record Ponto(long id, String bairro, Coordenada coord) { }

    public record RotaVeiculo(List<Ponto> paradas, double distanciaKm) { }

    public record Resultado(List<RotaVeiculo> rotas, double distanciaTotalKm) { }

    private Roteirizador() { }

    // ------------------------------------------------------------------ distância

    public static double haversine(Coordenada a, Coordenada b) {
        double la1 = Math.toRadians(a.lat());
        double lo1 = Math.toRadians(a.lon());
        double la2 = Math.toRadians(b.lat());
        double lo2 = Math.toRadians(b.lon());
        double h = Math.pow(Math.sin((la2 - la1) / 2), 2)
                + Math.cos(la1) * Math.cos(la2) * Math.pow(Math.sin((lo2 - lo1) / 2), 2);
        return 2 * RAIO_TERRA_KM * Math.asin(Math.sqrt(h));
    }

    public static double distancia(Coordenada a, Coordenada b) {
        return haversine(a, b) * FATOR_CIRCUIDADE;
    }

    /** d(depósito, p1) + Σ d(pi, pi+1) + d(pn, depósito). */
    public static double custoRota(Coordenada deposito, List<Ponto> seq) {
        if (seq.isEmpty()) {
            return 0.0;
        }
        double d = distancia(deposito, seq.get(0).coord());
        for (int i = 0; i + 1 < seq.size(); i++) {
            d += distancia(seq.get(i).coord(), seq.get(i + 1).coord());
        }
        d += distancia(seq.get(seq.size() - 1).coord(), deposito);
        return d;
    }

    // ------------------------------------------------------------------ API

    public static Resultado roteirizar(Coordenada deposito, List<Ponto> pontosEmOrdemDeAgendamento,
                                       int nVeiculos, Condicao condicao) {
        if (nVeiculos < 1) {
            throw new IllegalArgumentException("é preciso ao menos um veículo");
        }
        List<Ponto> pontos = List.copyOf(pontosEmOrdemDeAgendamento);
        int k = Math.min(nVeiculos, pontos.size());
        List<List<Ponto>> grupos = k == 0 ? List.of() : kmeans(pontos, k);

        List<RotaVeiculo> rotas = new ArrayList<>();
        double total = 0.0;
        for (List<Ponto> g : grupos) {
            List<Ponto> seq = switch (condicao) {
                case ORDEM_AGENDAMENTO -> ordemAgendamento(g, pontos);
                case VARREDURA -> varredura(deposito, g);
                case OTIMIZADA -> doisOpt(deposito, vizinhoMaisProximo(deposito, g));
            };
            double custo = custoRota(deposito, seq);
            total += custo;
            rotas.add(new RotaVeiculo(List.copyOf(seq), custo));
        }
        return new Resultado(List.copyOf(rotas), total);
    }

    // ------------------------------------------------------------------ partição

    static List<List<Ponto>> kmeans(List<Ponto> pontos, int k) {
        PythonRandom rnd = new PythonRandom(SEMENTE);
        List<Coordenada> cent = new ArrayList<>();
        for (Ponto p : rnd.sample(pontos, k)) {
            cent.add(p.coord());
        }
        List<List<Ponto>> grupos = new ArrayList<>();
        for (int it = 0; it < MAX_ITERACOES_KMEANS; it++) {
            grupos = new ArrayList<>();
            for (int c = 0; c < k; c++) {
                grupos.add(new ArrayList<>());
            }
            for (Ponto p : pontos) {
                int melhor = 0;
                double melhorD = haversine(cent.get(0), p.coord());
                for (int c = 1; c < k; c++) {
                    double d = haversine(cent.get(c), p.coord());
                    if (d < melhorD) {
                        melhorD = d;
                        melhor = c;
                    }
                }
                grupos.get(melhor).add(p);
            }
            List<Coordenada> novo = new ArrayList<>();
            for (int c = 0; c < k; c++) {
                List<Ponto> g = grupos.get(c);
                if (g.isEmpty()) {
                    novo.add(cent.get(c));
                } else {
                    double sLat = 0.0;
                    double sLon = 0.0;
                    for (Ponto p : g) {
                        sLat += p.coord().lat();
                    }
                    for (Ponto p : g) {
                        sLon += p.coord().lon();
                    }
                    novo.add(new Coordenada(sLat / g.size(), sLon / g.size()));
                }
            }
            if (novo.equals(cent)) {
                break;
            }
            cent = novo;
        }
        return grupos;
    }

    // ------------------------------------------------------------------ sequenciamentos

    /**
     * Ordem de agendamento: a equipe conclui um bairro antes de passar ao seguinte e, dentro do
     * bairro, visita na ordem de id do agendamento. Os bairros são percorridos na ordem em que
     * aparecem pela primeira vez na fila de agendamentos.
     */
    static List<Ponto> ordemAgendamento(List<Ponto> grupo, List<Ponto> todosEmOrdem) {
        Map<String, Integer> ordemBairro = new LinkedHashMap<>();
        for (Ponto p : todosEmOrdem) {
            ordemBairro.putIfAbsent(p.bairro(), ordemBairro.size());
        }
        List<Ponto> seq = new ArrayList<>(grupo);
        seq.sort(Comparator.<Ponto>comparingInt(p -> ordemBairro.get(p.bairro()))
                .thenComparingLong(Ponto::id));
        return seq;
    }

    /** Varredura por ângulo polar em torno do depósito (como um planejador faria sobre o mapa). */
    static List<Ponto> varredura(Coordenada deposito, List<Ponto> grupo) {
        List<Ponto> seq = new ArrayList<>(grupo);
        seq.sort(Comparator.comparingDouble(p ->
                Math.atan2(p.coord().lat() - deposito.lat(), p.coord().lon() - deposito.lon())));
        return seq;
    }

    static List<Ponto> vizinhoMaisProximo(Coordenada deposito, List<Ponto> grupo) {
        List<Ponto> restantes = new ArrayList<>(grupo);
        List<Ponto> ordem = new ArrayList<>();
        Coordenada atual = deposito;
        while (!restantes.isEmpty()) {
            int melhor = 0;
            double melhorD = distancia(atual, restantes.get(0).coord());
            for (int i = 1; i < restantes.size(); i++) {
                double d = distancia(atual, restantes.get(i).coord());
                if (d < melhorD) {
                    melhorD = d;
                    melhor = i;
                }
            }
            Ponto p = restantes.remove(melhor);
            ordem.add(p);
            atual = p.coord();
        }
        return ordem;
    }

    /** 2-opt de primeira melhora, idêntico ao laço da simulação de referência. */
    static List<Ponto> doisOpt(Coordenada deposito, List<Ponto> seq) {
        List<Ponto> melhor = new ArrayList<>(seq);
        boolean melhorou = true;
        while (melhorou) {
            melhorou = false;
            for (int i = 0; i < melhor.size() - 1; i++) {
                for (int j = i + 2; j < melhor.size(); j++) {
                    List<Ponto> cand = new ArrayList<>(melhor.subList(0, i + 1));
                    List<Ponto> meio = new ArrayList<>(melhor.subList(i + 1, j + 1));
                    Collections.reverse(meio);
                    cand.addAll(meio);
                    cand.addAll(melhor.subList(j + 1, melhor.size()));
                    if (custoRota(deposito, cand) < custoRota(deposito, melhor) - 1e-9) {
                        melhor = cand;
                        melhorou = true;
                    }
                }
            }
        }
        return melhor;
    }
}
