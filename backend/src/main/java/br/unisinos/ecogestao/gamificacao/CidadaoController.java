package br.unisinos.ecogestao.gamificacao;

import br.unisinos.ecogestao.shared.seguranca.UsuarioLogado;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/cidadao")
class CidadaoController {

    private final PainelCidadaoService painel;
    private final RecompensaService recompensas;

    CidadaoController(PainelCidadaoService painel, RecompensaService recompensas) {
        this.painel = painel;
        this.recompensas = recompensas;
    }

    @GetMapping("/painel")
    PainelCidadaoService.Painel painel(@AuthenticationPrincipal Jwt jwt) {
        return painel.painel(UsuarioLogado.id(jwt));
    }

    @GetMapping("/recompensas")
    RecompensaService.Catalogo recompensas(@AuthenticationPrincipal Jwt jwt) {
        return recompensas.catalogo(UsuarioLogado.id(jwt));
    }

    @PostMapping("/recompensas/{id}/resgatar")
    @ResponseStatus(HttpStatus.CREATED)
    RecompensaService.Resgate resgatar(@AuthenticationPrincipal Jwt jwt, @PathVariable long id) {
        return recompensas.resgatar(UsuarioLogado.id(jwt), id);
    }
}
