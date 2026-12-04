package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.cadastro.UsuarioQuery.EnderecoResumo;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/** Endereços com localização em GEOGRAPHY(POINT, 4326), via PostGIS. */
@Repository
public class EnderecoDao {

    private static final String SELECT = """
            select id, usuario_id, logradouro, numero, bairro,
                   ST_Y(localizacao::geometry) as lat, ST_X(localizacao::geometry) as lon
              from endereco
            """;

    private static final RowMapper<EnderecoResumo> MAPPER = (rs, i) -> new EnderecoResumo(
            rs.getLong("id"), rs.getLong("usuario_id"), rs.getString("logradouro"), rs.getString("numero"),
            rs.getString("bairro"), rs.getDouble("lat"), rs.getDouble("lon"));

    private final JdbcTemplate jdbc;

    EnderecoDao(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public long inserir(long usuarioId, String logradouro, String numero, String bairro, double lat, double lon) {
        return jdbc.queryForObject("""
                insert into endereco (usuario_id, logradouro, numero, bairro, localizacao)
                values (?, ?, ?, ?, ST_SetSRID(ST_MakePoint(?, ?), 4326)::geography)
                returning id
                """, Long.class, usuarioId, logradouro, numero, bairro, lon, lat);
    }

    public Optional<EnderecoResumo> porId(long id) {
        return jdbc.query(SELECT + " where id = ?", MAPPER, id).stream().findFirst();
    }

    public List<EnderecoResumo> doUsuario(long usuarioId) {
        return jdbc.query(SELECT + " where usuario_id = ? order by id", MAPPER, usuarioId);
    }
}
