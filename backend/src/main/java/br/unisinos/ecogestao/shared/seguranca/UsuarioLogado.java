package br.unisinos.ecogestao.shared.seguranca;

import org.springframework.security.oauth2.jwt.Jwt;

/** Leitura do usuário autenticado a partir do JWT. */
public final class UsuarioLogado {

    private UsuarioLogado() { }

    public static long id(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
