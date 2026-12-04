package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.cadastro.UsuarioQuery.EnderecoResumo;
import br.unisinos.ecogestao.shared.seguranca.UsuarioLogado;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class CidadaoEnderecoController {

    private final EnderecoDao enderecos;

    CidadaoEnderecoController(EnderecoDao enderecos) {
        this.enderecos = enderecos;
    }

    @GetMapping("/api/cidadao/enderecos")
    List<EnderecoResumo> meus(@AuthenticationPrincipal Jwt jwt) {
        return enderecos.doUsuario(UsuarioLogado.id(jwt));
    }
}
