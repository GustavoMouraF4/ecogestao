package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.cadastro.UsuarioQuery;
import br.unisinos.ecogestao.shared.Papel;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Transactional(readOnly = true)
class UsuarioQueryImpl implements UsuarioQuery {

    private final UsuarioRepository usuarios;
    private final EnderecoDao enderecos;

    UsuarioQueryImpl(UsuarioRepository usuarios, EnderecoDao enderecos) {
        this.usuarios = usuarios;
        this.enderecos = enderecos;
    }

    private static UsuarioResumo resumo(Usuario u) {
        return new UsuarioResumo(u.getId(), u.getNome(), u.getEmail(), u.getPapel(), u.getBairro());
    }

    @Override
    public Optional<UsuarioResumo> porId(long id) {
        return usuarios.findById(id).map(UsuarioQueryImpl::resumo);
    }

    @Override
    public Optional<UsuarioResumo> porEmail(String email) {
        return usuarios.findByEmailIgnoreCase(email).map(UsuarioQueryImpl::resumo);
    }

    @Override
    public Map<Long, String> nomes(Collection<Long> ids) {
        Map<Long, String> m = new HashMap<>();
        usuarios.findAllById(ids).forEach(u -> m.put(u.getId(), u.getNome()));
        return m;
    }

    @Override
    public List<Long> idsPorPapel(Papel papel) {
        return usuarios.idsPorPapel(papel);
    }

    @Override
    public Optional<EnderecoResumo> endereco(long enderecoId) {
        return enderecos.porId(enderecoId);
    }

    @Override
    public Optional<EnderecoResumo> enderecoPrincipal(long usuarioId) {
        return enderecos.doUsuario(usuarioId).stream().findFirst();
    }

    @Override
    public List<EnderecoResumo> enderecosDo(long usuarioId) {
        return enderecos.doUsuario(usuarioId);
    }
}
