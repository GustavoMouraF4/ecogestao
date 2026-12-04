package br.unisinos.ecogestao.gamificacao;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
class GamificacaoDao {

    record Saldo(long cidadaoId, int pontos, int pontosResgatados, int nivel, BigDecimal kgAcumulado, int coletas,
                 int ofensivaDias, Instant ultimaAtividade) { }

    record Missao(long id, String titulo, String tipo, BigDecimal meta, int recompensa) { }

    record Progresso(long missaoId, BigDecimal progresso, Instant concluidaEm) { }

    record Conquista(long id, String codigo, String titulo, String descricao, Instant obtidaEm) { }

    record Recompensa(long id, String titulo, String descricao, int custo, String parceiro) { }

    record LinhaRanking(long cidadaoId, BigDecimal kg) { }

    private final JdbcTemplate jdbc;

    GamificacaoDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    // ------------------------------------------------------------ idempotência

    /** true se o evento ainda não tinha sido processado (e agora fica registrado). */
    boolean registrarEvento(java.util.UUID eventoId) {
        return jdbc.update("insert into evento_processado (evento_id) values (?) on conflict do nothing",
                eventoId) == 1;
    }

    boolean eventoProcessado(java.util.UUID eventoId) {
        Integer n = jdbc.queryForObject("select count(*) from evento_processado where evento_id = ?",
                Integer.class, eventoId);
        return n != null && n > 0;
    }

    // ------------------------------------------------------------ saldo

    void garantirSaldo(long cidadaoId) {
        jdbc.update("insert into saldo_cidadao (cidadao_id) values (?) on conflict do nothing", cidadaoId);
    }

    Optional<Saldo> saldo(long cidadaoId, boolean bloquear) {
        return jdbc.query("""
                select cidadao_id, pontos, pontos_resgatados, nivel, kg_acumulado, coletas, ofensiva_dias,
                       ultima_atividade from saldo_cidadao where cidadao_id = ?
                """ + (bloquear ? " for update" : ""),
                (rs, i) -> new Saldo(rs.getLong(1), rs.getInt(2), rs.getInt(3), rs.getInt(4), rs.getBigDecimal(5),
                        rs.getInt(6), rs.getInt(7), instante(rs.getTimestamp(8))), cidadaoId).stream().findFirst();
    }

    void salvar(Saldo s) {
        jdbc.update("""
                update saldo_cidadao set pontos = ?, pontos_resgatados = ?, nivel = ?, kg_acumulado = ?, coletas = ?,
                       ofensiva_dias = ?, ultima_atividade = ? where cidadao_id = ?
                """, s.pontos(), s.pontosResgatados(), s.nivel(), s.kgAcumulado(), s.coletas(), s.ofensivaDias(),
                s.ultimaAtividade() == null ? null : Timestamp.from(s.ultimaAtividade()), s.cidadaoId());
    }

    // ------------------------------------------------------------ missões

    void garantirMissoes(LocalDate semana) {
        String sql = "insert into missao (titulo, tipo, meta, pontos_recompensa, semana_ref) values (?, ?, ?, ?, ?) "
                + "on conflict (tipo, semana_ref) do nothing";
        jdbc.update(sql, "Separar 3 materiais diferentes", "MATERIAIS_DISTINTOS", 3, 100, semana);
        jdbc.update(sql, "Entregar 10 kg no mês", "KG_ENTREGUES", 10, 150, semana);
        jdbc.update(sql, "Convidar um vizinho", "CONVITE", 1, 200, semana);
    }

    List<Missao> missoes(LocalDate semana) {
        return jdbc.query("""
                select id, titulo, tipo, meta, pontos_recompensa from missao where semana_ref = ?
                 order by case tipo when 'MATERIAIS_DISTINTOS' then 1 when 'KG_ENTREGUES' then 2 else 3 end
                """, (rs, i) -> new Missao(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getBigDecimal(4),
                rs.getInt(5)), semana);
    }

    Optional<Progresso> progresso(long cidadaoId, long missaoId) {
        return jdbc.query("select missao_id, progresso, concluida_em from missao_progresso "
                        + "where cidadao_id = ? and missao_id = ?",
                (rs, i) -> new Progresso(rs.getLong(1), rs.getBigDecimal(2), instante(rs.getTimestamp(3))),
                cidadaoId, missaoId).stream().findFirst();
    }

    void salvarProgresso(long cidadaoId, long missaoId, BigDecimal progresso, Instant concluidaEm) {
        jdbc.update("""
                insert into missao_progresso (cidadao_id, missao_id, progresso, concluida_em) values (?, ?, ?, ?)
                on conflict (cidadao_id, missao_id) do update set progresso = excluded.progresso,
                       concluida_em = excluded.concluida_em
                """, cidadaoId, missaoId, progresso, concluidaEm == null ? null : Timestamp.from(concluidaEm));
    }

    void registrarMaterial(long cidadaoId, long missaoId, String material) {
        jdbc.update("insert into missao_material (cidadao_id, missao_id, material) values (?, ?, ?) "
                + "on conflict do nothing", cidadaoId, missaoId, material);
    }

    int materiaisNaMissao(long cidadaoId, long missaoId) {
        Integer n = jdbc.queryForObject("select count(*) from missao_material where cidadao_id = ? and missao_id = ?",
                Integer.class, cidadaoId, missaoId);
        return n == null ? 0 : n;
    }

    int materiaisDistintosHistorico(long cidadaoId) {
        Integer n = jdbc.queryForObject("select count(distinct material) from missao_material where cidadao_id = ?",
                Integer.class, cidadaoId);
        return n == null ? 0 : n;
    }

    int missoesConcluidas(long cidadaoId) {
        Integer n = jdbc.queryForObject("select count(*) from missao_progresso where cidadao_id = ? "
                + "and concluida_em is not null", Integer.class, cidadaoId);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------ conquistas

    List<Conquista> conquistas(long cidadaoId) {
        return jdbc.query("""
                select c.id, c.codigo, c.titulo, c.descricao, o.obtida_em
                  from conquista c left join conquista_obtida o on o.conquista_id = c.id and o.cidadao_id = ?
                 order by c.ordem
                """, (rs, i) -> new Conquista(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4),
                instante(rs.getTimestamp(5))), cidadaoId);
    }

    void conceder(long cidadaoId, String codigo, Instant quando) {
        jdbc.update("""
                insert into conquista_obtida (cidadao_id, conquista_id, obtida_em)
                select ?, id, ? from conquista where codigo = ?
                on conflict do nothing
                """, cidadaoId, Timestamp.from(quando), codigo);
    }

    // ------------------------------------------------------------ ranking

    void somarRanking(long cidadaoId, LocalDate mes, String bairro, BigDecimal kg) {
        jdbc.update("""
                insert into ranking_mensal (cidadao_id, mes_ref, bairro, kg) values (?, ?, ?, ?)
                on conflict (cidadao_id, mes_ref) do update set kg = ranking_mensal.kg + excluded.kg
                """, cidadaoId, mes, bairro, kg);
    }

    Optional<LinhaRanking> linhaRanking(long cidadaoId, LocalDate mes) {
        return jdbc.query("select cidadao_id, kg from ranking_mensal where cidadao_id = ? and mes_ref = ?",
                (rs, i) -> new LinhaRanking(rs.getLong(1), rs.getBigDecimal(2)), cidadaoId, mes)
                .stream().findFirst();
    }

    Optional<String> bairroNoRanking(long cidadaoId, LocalDate mes) {
        return jdbc.query("select bairro from ranking_mensal where cidadao_id = ? and mes_ref = ?",
                (rs, i) -> rs.getString(1), cidadaoId, mes).stream().findFirst();
    }

    List<LinhaRanking> lideres(String bairro, LocalDate mes, int limite) {
        return jdbc.query("""
                select cidadao_id, kg from ranking_mensal where bairro = ? and mes_ref = ?
                 order by kg desc, cidadao_id limit ?
                """, (rs, i) -> new LinhaRanking(rs.getLong(1), rs.getBigDecimal(2)), bairro, mes, limite);
    }

    int participantes(String bairro, LocalDate mes) {
        Integer n = jdbc.queryForObject("select count(*) from ranking_mensal where bairro = ? and mes_ref = ?",
                Integer.class, bairro, mes);
        return n == null ? 0 : n;
    }

    /** Posição = 1 + quantos têm mais kg (empate pelo menor id, como na listagem). */
    int posicao(String bairro, LocalDate mes, long cidadaoId, BigDecimal kg) {
        Integer n = jdbc.queryForObject("""
                select count(*) from ranking_mensal where bairro = ? and mes_ref = ?
                   and (kg > ? or (kg = ? and cidadao_id < ?))
                """, Integer.class, bairro, mes, kg, kg, cidadaoId);
        return (n == null ? 0 : n) + 1;
    }

    // ------------------------------------------------------------ recompensas

    List<Recompensa> recompensas() {
        return jdbc.query("select id, titulo, descricao, custo_pontos, parceiro from recompensa where ativo "
                        + "order by custo_pontos",
                (rs, i) -> new Recompensa(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                        rs.getString(5)));
    }

    Optional<Recompensa> recompensa(long id) {
        return jdbc.query("select id, titulo, descricao, custo_pontos, parceiro from recompensa where ativo and id = ?",
                (rs, i) -> new Recompensa(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getInt(4),
                        rs.getString(5)), id).stream().findFirst();
    }

    long registrarResgate(long cidadaoId, long recompensaId, Instant quando, String codigo) {
        return jdbc.queryForObject("insert into resgate (cidadao_id, recompensa_id, resgatado_em, codigo) "
                + "values (?, ?, ?, ?) returning id", Long.class, cidadaoId, recompensaId, Timestamp.from(quando), codigo);
    }

    int resgates(long cidadaoId) {
        Integer n = jdbc.queryForObject("select count(*) from resgate where cidadao_id = ?", Integer.class, cidadaoId);
        return n == null ? 0 : n;
    }
}
