package br.unisinos.ecogestao.rotas;

import br.unisinos.ecogestao.shared.eventos.AgendamentoCriado;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/** Acesso às tabelas do módulo de rotas: veiculo, fila_rota, rota e parada. */
@Repository
class RotasDao {

    record Veiculo(long id, String placa, BigDecimal capacidadeKg) { }

    record Pendente(long agendamentoId, long cidadaoId, String bairro, String logradouro, String numero,
                    double lat, double lon, String materiais, BigDecimal pesoEstimadoKg) { }

    record RotaRow(long id, long veiculoId, String placa, double distanciaKm, String status) { }

    record ParadaRow(long id, long rotaId, int ordem, String status, long agendamentoId, long cidadaoId,
                     String bairro, String logradouro, String numero, double lat, double lon, String materiais,
                     BigDecimal pesoEstimadoKg) { }

    private final JdbcTemplate jdbc;

    RotasDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // ------------------------------------------------------------ veículos

    List<Veiculo> veiculos(long cooperativaId) {
        return jdbc.query("select id, placa, capacidade_kg from veiculo where cooperativa_id = ? order by id",
                (rs, i) -> new Veiculo(rs.getLong(1), rs.getString(2), rs.getBigDecimal(3)), cooperativaId);
    }

    void inserirVeiculo(long cooperativaId, String placa, BigDecimal capacidade) {
        jdbc.update("insert into veiculo (cooperativa_id, placa, capacidade_kg) values (?, ?, ?) "
                + "on conflict (placa) do nothing", cooperativaId, placa, capacidade);
    }

    // ------------------------------------------------------------ fila

    void enfileirar(AgendamentoCriado e) {
        jdbc.update("""
                insert into fila_rota (agendamento_id, cidadao_id, data, bairro, logradouro, numero, lat, lon,
                                       materiais, peso_estimado_kg)
                values (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                on conflict (agendamento_id) do nothing
                """, e.agendamentoId(), e.cidadaoId(), e.data(), e.bairro(), e.logradouro(), e.numero(),
                e.lat(), e.lon(), String.join(",", e.materiais()), e.pesoEstimadoKg());
    }

    /** Pendentes da data em ordem de agendamento (id crescente): é a ordem de entrada do roteirizador. */
    List<Pendente> pendentes(LocalDate data) {
        return jdbc.query("""
                select agendamento_id, cidadao_id, bairro, logradouro, numero, lat, lon, materiais, peso_estimado_kg
                  from fila_rota where data = ? and not roteirizado order by agendamento_id
                """, (rs, i) -> new Pendente(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getString(5), rs.getDouble(6), rs.getDouble(7), rs.getString(8), rs.getBigDecimal(9)), data);
    }

    int contarPendentes(LocalDate data) {
        Integer n = jdbc.queryForObject("select count(*) from fila_rota where data = ? and not roteirizado",
                Integer.class, data);
        return n == null ? 0 : n;
    }

    void marcarRoteirizados(List<Long> agendamentoIds) {
        jdbc.batchUpdate("update fila_rota set roteirizado = true where agendamento_id = ?",
                agendamentoIds.stream().map(id -> new Object[]{id}).toList());
    }

    // ------------------------------------------------------------ rotas e paradas

    long inserirRota(long cooperativaId, long veiculoId, LocalDate data, double distanciaKm) {
        return jdbc.queryForObject("""
                insert into rota (cooperativa_id, veiculo_id, data, distancia_km, status)
                values (?, ?, ?, ?, 'PLANEJADA') returning id
                """, Long.class, cooperativaId, veiculoId, data, distanciaKm);
    }

    void inserirParada(long rotaId, long agendamentoId, int ordem) {
        jdbc.update("insert into parada (rota_id, agendamento_id, ordem, status) values (?, ?, ?, 'PENDENTE')",
                rotaId, agendamentoId, ordem);
    }

    List<RotaRow> rotas(long cooperativaId, LocalDate data) {
        return jdbc.query("""
                select r.id, r.veiculo_id, v.placa, r.distancia_km, r.status
                  from rota r join veiculo v on v.id = r.veiculo_id
                 where r.cooperativa_id = ? and r.data = ? order by r.veiculo_id
                """, (rs, i) -> new RotaRow(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getDouble(4),
                rs.getString(5)), cooperativaId, data);
    }

    private static final String SELECT_PARADA = """
            select p.id, p.rota_id, p.ordem, p.status, f.agendamento_id, f.cidadao_id, f.bairro, f.logradouro,
                   f.numero, f.lat, f.lon, f.materiais, f.peso_estimado_kg
              from parada p join fila_rota f on f.agendamento_id = p.agendamento_id
            """;

    private static ParadaRow mapParada(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new ParadaRow(rs.getLong(1), rs.getLong(2), rs.getInt(3), rs.getString(4), rs.getLong(5),
                rs.getLong(6), rs.getString(7), rs.getString(8), rs.getString(9), rs.getDouble(10),
                rs.getDouble(11), rs.getString(12), rs.getBigDecimal(13));
    }

    List<ParadaRow> paradas(long rotaId) {
        return jdbc.query(SELECT_PARADA + " where p.rota_id = ? order by p.ordem",
                (rs, i) -> mapParada(rs), rotaId);
    }

    Optional<ParadaRow> parada(long paradaId) {
        return jdbc.query(SELECT_PARADA + " where p.id = ?", (rs, i) -> mapParada(rs), paradaId)
                .stream().findFirst();
    }

    Optional<Long> cooperativaDaRota(long rotaId) {
        return jdbc.query("select cooperativa_id from rota where id = ?", (rs, i) -> rs.getLong(1), rotaId)
                .stream().findFirst();
    }

    void marcarParadaColetada(long paradaId) {
        jdbc.update("update parada set status = 'COLETADO' where id = ?", paradaId);
        jdbc.update("""
                update rota r set status = case
                    when not exists (select 1 from parada p where p.rota_id = r.id and p.status = 'PENDENTE')
                        then 'CONCLUIDA' else 'EM_EXECUCAO' end
                 where r.id = (select rota_id from parada where id = ?)
                """, paradaId);
    }
}
