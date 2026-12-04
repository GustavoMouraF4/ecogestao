package br.unisinos.ecogestao.indicadores;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Repository
class IndicadoresDao {

    record Bairro(String bairro, BigDecimal massaKg, int atendidos, int total) { }

    record Cooperativa(long cooperativaId, int coletas, BigDecimal massaKg, BigDecimal km) { }

    record Mensal(LocalDate mes, BigDecimal massaKg, BigDecimal km) { }

    record LinhaMaterial(String bairro, String material, BigDecimal massaKg) { }

    private final JdbcTemplate jdbc;

    IndicadoresDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    boolean registrarEvento(UUID id) {
        return jdbc.update("insert into indicador_evento_processado (evento_id) values (?) on conflict do nothing",
                id) == 1;
    }

    // ------------------------------------------------------------ escrita (consumidores e carga)

    void somarMassaBairro(String bairro, LocalDate mes, BigDecimal kg) {
        jdbc.update("""
                insert into agregado_bairro (bairro, mes_ref, massa_kg) values (?, ?, ?)
                on conflict (bairro, mes_ref) do update set massa_kg = agregado_bairro.massa_kg + excluded.massa_kg
                """, bairro, mes, kg);
    }

    /** Conta o domicílio uma única vez por mês. */
    void contarDomicilio(long cidadaoId, String bairro, LocalDate mes) {
        int novo = jdbc.update("insert into domicilio_atendido (cidadao_id, mes_ref, bairro) values (?, ?, ?) "
                + "on conflict do nothing", cidadaoId, mes, bairro);
        if (novo == 1) {
            jdbc.update("""
                    insert into agregado_bairro (bairro, mes_ref, domicilios_atendidos) values (?, ?, 1)
                    on conflict (bairro, mes_ref)
                    do update set domicilios_atendidos = agregado_bairro.domicilios_atendidos + 1
                    """, bairro, mes);
        }
    }

    void somarMaterial(String bairro, LocalDate mes, String material, BigDecimal kg) {
        jdbc.update("""
                insert into agregado_material (bairro, mes_ref, material, massa_kg) values (?, ?, ?, ?)
                on conflict (bairro, mes_ref, material)
                do update set massa_kg = agregado_material.massa_kg + excluded.massa_kg
                """, bairro, mes, material, kg);
    }

    void somarCooperativa(long coop, LocalDate mes, int coletas, BigDecimal kg, BigDecimal km) {
        jdbc.update("""
                insert into agregado_cooperativa (cooperativa_id, mes_ref, coletas, massa_kg, km_rodados)
                values (?, ?, ?, ?, ?)
                on conflict (cooperativa_id, mes_ref) do update set
                    coletas = agregado_cooperativa.coletas + excluded.coletas,
                    massa_kg = agregado_cooperativa.massa_kg + excluded.massa_kg,
                    km_rodados = agregado_cooperativa.km_rodados + excluded.km_rodados
                """, coop, mes, coletas, kg, km);
    }

    void somarDia(LocalDate dia, BigDecimal kg) {
        jdbc.update("""
                insert into agregado_dia (dia, coletas, massa_kg) values (?, 1, ?)
                on conflict (dia) do update set coletas = agregado_dia.coletas + 1,
                    massa_kg = agregado_dia.massa_kg + excluded.massa_kg
                """, dia, kg);
    }

    record Dia(int coletas, BigDecimal massaKg) { }

    Dia dia(LocalDate dia) {
        return jdbc.query("select coletas, massa_kg from agregado_dia where dia = ?",
                (rs, i) -> new Dia(rs.getInt(1), rs.getBigDecimal(2)), dia).stream().findFirst()
                .orElse(new Dia(0, BigDecimal.ZERO));
    }

    void marcarAtivo(long cidadaoId, LocalDate mes) {
        jdbc.update("insert into cidadao_ativo (cidadao_id, mes_ref) values (?, ?) on conflict do nothing",
                cidadaoId, mes);
    }

    void definirBairro(String bairro, LocalDate mes, BigDecimal massa, int atendidos, int total) {
        jdbc.update("""
                insert into agregado_bairro (bairro, mes_ref, massa_kg, domicilios_atendidos, domicilios_total)
                values (?, ?, ?, ?, ?)
                on conflict (bairro, mes_ref) do update set massa_kg = excluded.massa_kg,
                    domicilios_atendidos = excluded.domicilios_atendidos, domicilios_total = excluded.domicilios_total
                """, bairro, mes, massa, atendidos, total);
    }

    boolean vazio() {
        Integer n = jdbc.queryForObject("select count(*) from agregado_bairro", Integer.class);
        return n == null || n == 0;
    }

    // ------------------------------------------------------------ leitura

    List<Bairro> bairros(LocalDate mes) {
        return jdbc.query("""
                select bairro, massa_kg, domicilios_atendidos, domicilios_total from agregado_bairro
                 where mes_ref = ? order by massa_kg desc, bairro
                """, (rs, i) -> new Bairro(rs.getString(1), rs.getBigDecimal(2), rs.getInt(3), rs.getInt(4)), mes);
    }

    List<Cooperativa> cooperativas(LocalDate mes) {
        return jdbc.query("""
                select cooperativa_id, coletas, massa_kg, km_rodados from agregado_cooperativa
                 where mes_ref = ? order by massa_kg desc
                """, (rs, i) -> new Cooperativa(rs.getLong(1), rs.getInt(2), rs.getBigDecimal(3), rs.getBigDecimal(4)),
                mes);
    }

    List<Mensal> mensal(LocalDate de, LocalDate ate) {
        return jdbc.query("""
                select mes_ref, sum(massa_kg), sum(km_rodados) from agregado_cooperativa
                 where mes_ref between ? and ? group by mes_ref order by mes_ref
                """, (rs, i) -> new Mensal(rs.getObject(1, LocalDate.class), rs.getBigDecimal(2), rs.getBigDecimal(3)),
                de, ate);
    }

    int cidadaosAtivos(LocalDate mes) {
        Integer n = jdbc.queryForObject("select count(*) from cidadao_ativo where mes_ref = ?", Integer.class, mes);
        return n == null ? 0 : n;
    }

    List<LinhaMaterial> materiais(LocalDate mes) {
        return jdbc.query("""
                select bairro, material, massa_kg from agregado_material where mes_ref = ? order by bairro, material
                """, (rs, i) -> new LinhaMaterial(rs.getString(1), rs.getString(2), rs.getBigDecimal(3)), mes);
    }
}
