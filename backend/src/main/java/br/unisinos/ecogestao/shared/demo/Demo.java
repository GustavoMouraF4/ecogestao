package br.unisinos.ecogestao.shared.demo;

/**
 * Identidades da carga de demonstração (profile {@code demo}). Senha de todos: {@value #SENHA}.
 * Cada módulo carrega os próprios dados a partir destas chaves, sem ler tabelas de outro módulo.
 */
public final class Demo {

    public static final String SENHA = "eco123";

    public static final String EMAIL_CIDADAO = "cidadao@ecogestao.dev";
    public static final String EMAIL_COOPERATIVA = "cooperativa@ecogestao.dev";
    public static final String EMAIL_PREFEITURA = "prefeitura@ecogestao.dev";
    public static final String EMAIL_COOP_VIDA_NOVA = "vidanova@ecogestao.dev";
    public static final String EMAIL_COOP_RECICLAR_UNIDOS = "reciclarunidos@ecogestao.dev";

    /** O cidadão de demonstração é o dono do ponto 14 da base (Rua Tiradentes, 866 — Centro). */
    public static final int PONTO_DO_CIDADAO = 14;

    /** Cidadãos do Centro no ranking do bairro (o de demonstração incluído). */
    public static final int PARTICIPANTES_CENTRO = 310;

    /** Ordem das cargas (ApplicationRunner). */
    public static final int ORDEM_CADASTRO = 10;
    public static final int ORDEM_ROTAS = 20;
    public static final int ORDEM_AGENDAMENTO = 30;
    public static final int ORDEM_GAMIFICACAO = 40;
    public static final int ORDEM_INDICADORES = 50;

    private Demo() { }

    public static String emailDoPonto(int pontoId) {
        return pontoId == PONTO_DO_CIDADAO ? EMAIL_CIDADAO : "ponto" + pontoId + "@demo.ecogestao.dev";
    }

    public static String emailMorador(int n) {
        return "morador" + n + "@demo.ecogestao.dev";
    }

    /** Nomes determinísticos para os cidadãos sintéticos. */
    public static String nome(int n) {
        String[] nomes = {"Ana", "Bruno", "Carla", "Daniel", "Elisa", "Fábio", "Gabriela", "Heitor", "Isabela",
                "João", "Karina", "Lucas", "Mariana", "Nicolas", "Olívia", "Paulo", "Rafaela", "Sérgio", "Tânia",
                "Vitor", "Júlia", "Rodrigo", "Letícia", "Mateus", "Patrícia", "Gustavo", "Renata", "Tiago",
                "Beatriz", "André", "Camila", "Diego", "Fernanda", "Leonardo", "Priscila", "Eduardo", "Luana"};
        String[] sobrenomes = {"Silva", "Santos", "Oliveira", "Souza", "Rodrigues", "Ferreira", "Alves", "Pereira",
                "Lima", "Gomes", "Costa", "Ribeiro", "Martins", "Carvalho", "Almeida", "Lopes", "Schmidt", "Kunz",
                "Becker", "Weber", "Müller", "Fischer", "Klein", "Wagner", "Moraes", "Barbosa", "Cardoso"};
        return nomes[n % nomes.length] + " " + sobrenomes[(n / nomes.length + n) % sobrenomes.length];
    }
}
