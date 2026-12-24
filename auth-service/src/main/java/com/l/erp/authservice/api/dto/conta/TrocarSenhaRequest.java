package com.l.erp.authservice.api.dto.conta;

import jakarta.validation.constraints.NotBlank;

public record TrocarSenhaRequest(
        @NotBlank(message = "Informe a senha atual") String senhaAtual,
        @NotBlank(message = "Informe a nova senha") String novaSenha,
        @NotBlank(message = "Confirme a nova senha") String confirmacaoSenha) {

    /** Senha nunca pode sair em log. */
    @Override
    public String toString() {
        return "TrocarSenhaRequest[***]";
    }
}
