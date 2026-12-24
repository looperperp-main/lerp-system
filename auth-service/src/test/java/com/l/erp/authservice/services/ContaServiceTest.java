package com.l.erp.authservice.services;

import com.l.erp.authservice.dominio.UserAccount;
import com.l.erp.authservice.repositorios.RefreshTokenRepository;
import com.l.erp.authservice.repositorios.UserAccountRepository;
import com.l.erp.authservice.repositorios.audit.AuditRepository;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.authservice.util.PasswordValidatorUtil;
import com.l.erp.common.exception.custom.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContaServiceTest {

    @Mock private UserAccountRepository userRepo;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private AuditRepository auditRepository;
    @Mock private AuditService auditService;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordValidatorUtil passwordValidatorUtil;
    @InjectMocks private ContaService service;

    private final UUID userId = UUID.randomUUID();

    private UserAccount usuario() {
        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setEmail("a@b.com");
        user.setPasswordHash("hash");
        user.setFailedLoginAttempts(0);
        when(userRepo.findById(userId)).thenReturn(Optional.of(user));
        return user;
    }

    @Test
    void senhaAtualErrada_contaTentativaENaoTroca() {
        UserAccount user = usuario();

        assertThatThrownBy(() -> service.trocarSenha(userId, "errada", "Nova", "Nova"))
                .isInstanceOf(BusinessException.class);

        assertThat(user.getFailedLoginAttempts()).isEqualTo(1);
        assertThat(user.getPasswordHash()).isEqualTo("hash");
        verify(refreshTokenRepository, never()).revokeAllActiveByUserId(any(), any());
    }

    @Test
    void senhaValida_trocaEEncerraAsSessoes() {
        UserAccount user = usuario();
        when(passwordEncoder.matches("atual", "hash")).thenReturn(true);
        when(passwordEncoder.matches("nova", "hash")).thenReturn(false);
        when(passwordEncoder.encode("nova")).thenReturn("hash-novo");

        service.trocarSenha(userId, "atual", "nova", "nova");

        assertThat(user.getPasswordHash()).isEqualTo("hash-novo");
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(userId), any());
    }
}
