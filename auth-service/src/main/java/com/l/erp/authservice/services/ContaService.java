package com.l.erp.authservice.services;

import com.l.erp.authservice.api.dto.conta.LoginRecenteDTO;
import com.l.erp.authservice.dominio.UserAccount;
import com.l.erp.authservice.repositorios.RefreshTokenRepository;
import com.l.erp.authservice.repositorios.UserAccountRepository;
import com.l.erp.authservice.repositorios.audit.AuditRepository;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.authservice.util.PasswordValidatorUtil;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.exception.custom.UserLockedException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Autosserviço do usuário logado ("Minha Conta"). O id sempre vem do token, nunca da requisição. */
@Service
public class ContaService {

    private static final List<String> ACOES_DE_LOGIN = List.of(
            Constants.LOGIN_SUCCESS, Constants.LOGIN_FAILED, Constants.LOGIN_LOCKED,
            Constants.TENANT_LOGIN_SUCCESS, Constants.TENANT_LOGIN_FAILED,
            Constants.PARTNER_LOGIN_SUCCESS, Constants.PARTNER_LOGIN_FAILED);

    private final UserAccountRepository userRepo;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditRepository auditRepository;
    private final AuditService auditService;
    private final PasswordEncoder passwordEncoder;
    private final PasswordValidatorUtil passwordValidatorUtil;

    public ContaService(UserAccountRepository userRepo, RefreshTokenRepository refreshTokenRepository,
                        AuditRepository auditRepository, AuditService auditService,
                        PasswordEncoder passwordEncoder, PasswordValidatorUtil passwordValidatorUtil) {
        this.userRepo = userRepo;
        this.refreshTokenRepository = refreshTokenRepository;
        this.auditRepository = auditRepository;
        this.auditService = auditService;
        this.passwordEncoder = passwordEncoder;
        this.passwordValidatorUtil = passwordValidatorUtil;
    }

    /**
     * Troca a própria senha e encerra todas as sessões. Errar a senha atual conta para o mesmo bloqueio
     * do login (um token roubado não vira força bruta), por isso a BusinessException não desfaz a transação.
     * Senha atual errada é 400, não 401: o front desloga em 401.
     */
    @Transactional(noRollbackFor = BusinessException.class)
    public void trocarSenha(UUID userId, String senhaAtual, String novaSenha, String confirmacaoSenha) {
        UserAccount user = userRepo.findById(userId)
                .orElseThrow(() -> new BusinessException(Constants.USUARIO_NAO_AUTENTICADO, HttpStatus.NOT_FOUND));

        if (user.getLockedUntil() != null) {
            if (Instant.now().isBefore(user.getLockedUntil())) {
                throw new UserLockedException(user.getLockedUntil());
            }
            user.setLockedUntil(null);
            user.setFailedLoginAttempts(0);
        }

        if (!passwordEncoder.matches(senhaAtual, user.getPasswordHash())) {
            registrarErro(user);
            throw new BusinessException(Constants.SENHA_ATUAL_INCORRETA, HttpStatus.BAD_REQUEST);
        }
        if (!novaSenha.equals(confirmacaoSenha)) {
            throw new BusinessException(Constants.SENHAS_NAO_CONFEREM, HttpStatus.BAD_REQUEST);
        }
        if (passwordEncoder.matches(novaSenha, user.getPasswordHash())) {
            throw new BusinessException(Constants.SENHA_IGUAL_ATUAL, HttpStatus.BAD_REQUEST);
        }
        String tenantName = user.getTenant() != null ? user.getTenant().getName() : null;
        passwordValidatorUtil.validatePassword(novaSenha, tenantName);

        user.setPasswordHash(passwordEncoder.encode(novaSenha));
        user.setFailedLoginAttempts(0);
        user.setLastUpdateDate(Instant.now());
        user.setLastUpdatedBy(user.getEmail());
        userRepo.save(user);
        refreshTokenRepository.revokeAllActiveByUserId(userId, Instant.now());

        auditService.logAuditEventWithActor(Constants.SENHA_ALTERADA, userId, Constants.USER, userId,
                Constants.SUCCESS, "Senha alterada pelo próprio usuário", null);
    }

    public List<LoginRecenteDTO> loginsRecentes(UUID userId) {
        return auditRepository.findTop10ByActorUserIdAndActionInOrderByEventDateDesc(userId, ACOES_DE_LOGIN).stream()
                .map(log -> new LoginRecenteDTO(log.getEventDate(), Constants.SUCCESS.equals(log.getResult())))
                .toList();
    }

    private void registrarErro(UserAccount user) {
        int tentativas = (user.getFailedLoginAttempts() == null ? 0 : user.getFailedLoginAttempts()) + 1;
        user.setFailedLoginAttempts(tentativas);
        if (tentativas >= Constants.MAX_FAILED_ATTEMPTS) {
            user.setLockedUntil(Instant.now().plus(Constants.LOCK_DURATION));
        }
        userRepo.save(user);
    }
}
