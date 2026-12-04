package br.unisinos.ecogestao.rotas;

import br.unisinos.ecogestao.shared.Relogio;
import br.unisinos.ecogestao.shared.seguranca.UsuarioLogado;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/cooperativa/rotas")
class RotaController {

    private final RotaService service;
    private final Relogio relogio;

    RotaController(RotaService service, Relogio relogio) {
        this.service = service;
        this.relogio = relogio;
    }

    record GerarRequest(LocalDate data) { }

    @PostMapping("/gerar")
    RotaService.RotaDoDia gerar(@AuthenticationPrincipal Jwt jwt, @RequestBody(required = false) GerarRequest req) {
        LocalDate data = req != null && req.data() != null ? req.data() : relogio.hoje();
        return service.gerar(UsuarioLogado.id(jwt), data);
    }

    @GetMapping("/hoje")
    RotaService.RotaDoDia hoje(@AuthenticationPrincipal Jwt jwt,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                               LocalDate data) {
        return service.doDia(UsuarioLogado.id(jwt), data != null ? data : relogio.hoje());
    }

    /** As três condições do Quadro 7 calculadas sobre os pontos da data. */
    @GetMapping("/comparativo")
    RotaService.Comparativo comparativo(@AuthenticationPrincipal Jwt jwt,
                                        @RequestParam(required = false)
                                        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return service.comparativo(UsuarioLogado.id(jwt), data != null ? data : relogio.hoje());
    }
}
