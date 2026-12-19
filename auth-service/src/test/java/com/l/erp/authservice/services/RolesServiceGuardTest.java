package com.l.erp.authservice.services;

import com.l.erp.authservice.dominio.Permission;
import com.l.erp.authservice.dominio.Role;
import com.l.erp.authservice.dominio.RolePermission;
import com.l.erp.authservice.dominio.UserRole;
import com.l.erp.authservice.repositorios.PermissionRepository;
import com.l.erp.authservice.repositorios.RolePermissionRepository;
import com.l.erp.authservice.repositorios.RoleRepository;
import com.l.erp.authservice.repositorios.TenantRepository;
import com.l.erp.authservice.repositorios.UserRoleRepository;
import com.l.erp.authservice.api.mappers.RoleMapper;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.exception.custom.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.MockedStatic;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RolesServiceGuardTest {

    @Mock RoleRepository roleRepository;
    @Mock PermissionRepository permissionRepository;
    @Mock RolePermissionRepository rolePermissionRepository;
    @Mock TenantRepository tenantRepository;
    @Mock RoleMapper roleMapper;
    @Mock AuditService auditService;
    @Mock UserRoleRepository userRoleRepository;
    @Mock RolesService self;

    @InjectMocks
    RolesService rolesService;

    @Test
    void platformPermission_withoutAssignAuthority_isForbidden() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();

        when(roleRepository.findById(roleId)).thenReturn(Optional.of(new Role()));
        Permission platform = new Permission();
        platform.setCode("REPASSE_EXECUTE");
        platform.setScope("PLATFORM");
        when(permissionRepository.findById(permissionId)).thenReturn(Optional.of(platform));

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(actorId));
            // ator não tem nenhuma role/permissão → não possui PLATFORM_PERMISSION_ASSIGN
            when(userRoleRepository.findAllByUserId(actorId)).thenReturn(List.of());

            assertThatThrownBy(() -> rolesService.addPermissionToRoleAndTenant(roleId, permissionId, 1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("PLATFORM");
        }
    }

    // ---- Teto de delegação (issue #70): ninguém concede o que não tem ----

    @Test
    void assignPermissions_ofWhichActorHoldsIt_isAllowed() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        arrange(roleId, permissionId, actorId, "PRODUTO_READ", "PRODUTO_READ");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(actorId));

            rolesService.assignPermissionsToRoleForTenant(roleId, List.of(permissionId), 1L);

            verify(self).assignPermissionsToRole(roleId, List.of(permissionId));
        }
    }

    @Test
    void assignPermissions_actorDoesNotHold_isForbidden() {
        UUID roleId = UUID.randomUUID();
        UUID permissionId = UUID.randomUUID();
        UUID actorId = UUID.randomUUID();
        arrange(roleId, permissionId, actorId, "PRODUTO_READ", "FATURAMENTO_EXECUTE");

        try (MockedStatic<SecurityUtils> mocked = mockStatic(SecurityUtils.class)) {
            mocked.when(SecurityUtils::getCurrentUserId).thenReturn(Optional.of(actorId));

            assertThatThrownBy(() -> rolesService.assignPermissionsToRoleForTenant(roleId, List.of(permissionId), 1L))
                    .isInstanceOf(BusinessException.class)
                    .hasMessageContaining("não possui");
            verifyNoInteractions(self);
        }
    }

    /** Ator tem {@code codeDoAtor}; a permissão a conceder (escopo TENANT) tem {@code codeAConceder}. */
    private void arrange(UUID roleId, UUID permissionId, UUID actorId, String codeDoAtor, String codeAConceder) {
        when(roleRepository.findByIdAndTenantId(roleId, 1L)).thenReturn(Optional.of(new Role()));
        Permission alvo = new Permission();
        alvo.setCode(codeAConceder);
        alvo.setScope("TENANT");
        when(permissionRepository.findById(permissionId)).thenReturn(Optional.of(alvo));

        Role roleDoAtor = new Role();
        roleDoAtor.setId(UUID.randomUUID());
        UserRole userRole = new UserRole();
        userRole.setRole(roleDoAtor);
        when(userRoleRepository.findAllByUserId(actorId)).thenReturn(List.of(userRole));
        Permission doAtor = new Permission();
        doAtor.setCode(codeDoAtor);
        RolePermission rp = new RolePermission();
        rp.setPermission(doAtor);
        when(rolePermissionRepository.findAllByRoleId(roleDoAtor.getId())).thenReturn(List.of(rp));
    }
}
