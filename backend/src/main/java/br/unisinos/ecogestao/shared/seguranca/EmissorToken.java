package br.unisinos.ecogestao.shared.seguranca;

import br.unisinos.ecogestao.shared.Papel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

/** Emite o JWT de sessão: subject = id do usuário, claims "papel" e "nome". */
@Component
public class EmissorToken {

    private final JwtEncoder encoder;
    private final Duration validade;

    EmissorToken(JwtEncoder encoder, @Value("${ecogestao.jwt.validade-horas:12}") long horas) {
        this.encoder = encoder;
        this.validade = Duration.ofHours(horas);
    }

    public String emitir(long usuarioId, Papel papel, String nome) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("ecogestao")
                .id(UUID.randomUUID().toString())
                .subject(Long.toString(usuarioId))
                .issuedAt(agora)
                .expiresAt(agora.plus(validade))
                .claim("papel", papel.name())
                .claim("nome", nome)
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }
}
