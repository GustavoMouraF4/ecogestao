package br.unisinos.ecogestao.cadastro;

import br.unisinos.ecogestao.shared.Papel;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Porta pública do módulo de cadastro. É a única forma de outro módulo obter dados de usuários e
 * endereços: nenhum módulo lê as tabelas {@code usuario} ou {@code endereco} diretamente.
 */
public interface UsuarioQuery {

    record UsuarioResumo(long id, String nome, String email, Papel papel, String bairro) { }

    record EnderecoResumo(long id, long usuarioId, String logradouro, String numero, String bairro,
                          double lat, double lon) { }

    Optional<UsuarioResumo> porId(long id);

    Optional<UsuarioResumo> porEmail(String email);

    /** Nome de exibição de cada usuário, para listas e rankings. */
    Map<Long, String> nomes(Collection<Long> ids);

    List<Long> idsPorPapel(Papel papel);

    Optional<EnderecoResumo> endereco(long enderecoId);

    /** Primeiro endereço cadastrado do usuário (para a cooperativa, é a sede/depósito). */
    Optional<EnderecoResumo> enderecoPrincipal(long usuarioId);

    List<EnderecoResumo> enderecosDo(long usuarioId);
}
