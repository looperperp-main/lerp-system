package com.l.erp.authservice.infra;

/** Falha ao assinar um JWT. Não é erro do cliente: cai no handler genérico (500 com stacktrace no log). */
public class TokenGenerationException extends RuntimeException {

    public TokenGenerationException(String message, Throwable cause) {
        super(message, cause);
    }
}
