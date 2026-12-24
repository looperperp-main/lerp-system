package com.l.erp.authservice.services;

import com.l.erp.authservice.api.dto.UserAccountDTO;
import com.l.erp.authservice.dominio.Role;
import com.l.erp.authservice.dominio.UserAccount;
import com.l.erp.authservice.dominio.UserRole;
import com.l.erp.authservice.repositorios.UserAccountRepository;
import com.l.erp.authservice.repositorios.UserRoleRepository;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceOwnerPasswordTest {

    @Mock UserAccountRepository userAccountRepository;
    @Mock UserRoleRepository userRoleRepository;

    @InjectMocks
    UserService userService;

    @Test
    void outroUsuarioNaoDefineSenhaDoProprietario() {
        UUID proprietarioId = UUID.randomUUID();
        Role role = new Role();
        role.setName(Constants.OWNER_ROLE_NAME);
        UserRole userRole = new UserRole();
        userRole.setRole(role);
        when(userAccountRepository.findByIdAndTenantId(proprietarioId, 1L))
                .thenReturn(Optional.of(new UserAccount()));
        when(userRoleRepository.findAllByUserId(proprietarioId)).thenReturn(List.of(userRole));
        UserAccountDTO dto = new UserAccountDTO(null, null, "dono@x.com", "NovaSenha!234567", "Dono",
                null, null, null, null, null, null);

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(UUID.randomUUID()));

            assertThatThrownBy(() -> userService.updateUserForTenant(proprietarioId, dto, 1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessage(Constants.SENHA_PROPRIETARIO_SO_PELO_PROPRIO);
            verify(userAccountRepository, never()).save(any());
        }
    }
}
