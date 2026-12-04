package br.unisinos.ecogestao.coleta;

import br.unisinos.ecogestao.shared.seguranca.UsuarioLogado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
class ColetaController {

    private final ColetaService service;

    ColetaController(ColetaService service) {
        this.service = service;
    }

    record RegistroColeta(@NotEmpty List<ColetaService.ItemPesado> itens) { }

    @PostMapping("/api/cooperativa/paradas/{paradaId}/coletar")
    @ResponseStatus(HttpStatus.CREATED)
    ColetaService.Registrada coletar(@AuthenticationPrincipal Jwt jwt, @PathVariable long paradaId,
                                     @Valid @RequestBody RegistroColeta req) {
        return service.registrar(UsuarioLogado.id(jwt), paradaId, req.itens());
    }
}
