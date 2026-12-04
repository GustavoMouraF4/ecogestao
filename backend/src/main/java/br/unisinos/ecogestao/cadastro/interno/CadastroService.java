package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.shared.Papel;
import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.web.ErroNegocio;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CadastroService {

    private final UsuarioRepository usuarios;
    private final EnderecoDao enderecos;
    private final PasswordEncoder encoder;
    private final Relogio relogio;

    CadastroService(UsuarioRepository usuarios, EnderecoDao enderecos, PasswordEncoder encoder, Relogio relogio) {
        this.usuarios = usuarios;
        this.enderecos = enderecos;
        this.encoder = encoder;
        this.relogio = relogio;
    }

    public record NovoEndereco(String logradouro, String numero, String bairro, double lat, double lon) { }

    /** Cria usuário; {@code senhaHash} pode vir pronto (carga em lote) ou ser nulo para usar {@code senha}. */
    @Transactional
    public Usuario criar(String nome, String email, String senha, String senhaHash, Papel papel, String bairro,
                         NovoEndereco endereco) {
        if (usuarios.existsByEmailIgnoreCase(email)) {
            throw ErroNegocio.conflito("e-mail já cadastrado");
        }
        String hash = senhaHash != null ? senhaHash : encoder.encode(senha);
        Usuario u = usuarios.save(new Usuario(nome, email.toLowerCase(), hash, papel, bairro, relogio.agora()));
        if (endereco != null) {
            enderecos.inserir(u.getId(), endereco.logradouro(), endereco.numero(), endereco.bairro(),
                    endereco.lat(), endereco.lon());
        }
        return u;
    }

    @Transactional(readOnly = true)
    public Usuario autenticar(String email, String senha) {
        return usuarios.findByEmailIgnoreCase(email)
                .filter(u -> encoder.matches(senha, u.getSenhaHash()))
                .orElseThrow(() -> new ErroNegocio(org.springframework.http.HttpStatus.UNAUTHORIZED,
                        "e-mail ou senha inválidos"));
    }
}
