package br.unisinos.ecogestao.shared.web;

import org.springframework.http.HttpStatus;

/** Erro de regra de negócio com o status HTTP correspondente. */
public class ErroNegocio extends RuntimeException {

    private final HttpStatus status;

    public ErroNegocio(HttpStatus status, String mensagem) {
        super(mensagem);
        this.status = status;
    }

    public HttpStatus status() {
        return status;
    }

    public static ErroNegocio naoEncontrado(String msg) {
        return new ErroNegocio(HttpStatus.NOT_FOUND, msg);
    }

    public static ErroNegocio proibido(String msg) {
        return new ErroNegocio(HttpStatus.FORBIDDEN, msg);
    }

    public static ErroNegocio conflito(String msg) {
        return new ErroNegocio(HttpStatus.CONFLICT, msg);
    }

    public static ErroNegocio invalido(String msg) {
        return new ErroNegocio(HttpStatus.UNPROCESSABLE_ENTITY, msg);
    }
}
