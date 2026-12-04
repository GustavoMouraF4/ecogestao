package br.unisinos.ecogestao.cadastro.interno;

import br.unisinos.ecogestao.shared.Papel;
import br.unisinos.ecogestao.shared.seguranca.EmissorToken;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
class AuthController {

    private final CadastroService cadastro;
    private final EmissorToken tokens;

    AuthController(CadastroService cadastro, EmissorToken tokens) {
        this.cadastro = cadastro;
        this.tokens = tokens;
    }

    record LoginRequest(@NotBlank String email, @NotBlank String senha) { }

    record EnderecoRequest(@NotBlank String logradouro, @NotBlank String numero, @NotBlank String bairro,
                           @NotNull Double lat, @NotNull Double lon) { }

    record RegistroRequest(@NotBlank String nome, @NotBlank @Email String email,
                           @NotBlank @Size(min = 6) String senha, @Valid @NotNull EnderecoRequest endereco) { }

    record TokenResponse(String token, Papel papel, String nome, long usuarioId) { }

    @PostMapping("/login")
    TokenResponse login(@Valid @RequestBody LoginRequest req) {
        Usuario u = cadastro.autenticar(req.email(), req.senha());
        return new TokenResponse(tokens.emitir(u.getId(), u.getPapel(), u.getNome()), u.getPapel(), u.getNome(), u.getId());
    }

    /** Cadastro aberto apenas para cidadãos; cooperativas e prefeitura são provisionadas. */
    @PostMapping("/registrar")
    @ResponseStatus(HttpStatus.CREATED)
    TokenResponse registrar(@Valid @RequestBody RegistroRequest req) {
        EnderecoRequest e = req.endereco();
        Usuario u = cadastro.criar(req.nome(), req.email(), req.senha(), null, Papel.CIDADAO, e.bairro(),
                new CadastroService.NovoEndereco(e.logradouro(), e.numero(), e.bairro(), e.lat(), e.lon()));
        return new TokenResponse(tokens.emitir(u.getId(), u.getPapel(), u.getNome()), u.getPapel(), u.getNome(), u.getId());
    }
}
