package com.l.erp.authservice;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.l.erp.authservice.api.controllers.AttributionsController;
import com.l.erp.authservice.api.dto.CurrentUser;
import com.l.erp.authservice.api.dto.UserRoleRequestDTO;
import com.l.erp.authservice.configuration.ObjectMapperConfig;
import com.l.erp.authservice.dominio.Role;
import com.l.erp.authservice.dominio.Tenant;
import com.l.erp.authservice.dominio.UserAccount;
import com.l.erp.authservice.dominio.UserRole;
import com.l.erp.authservice.dominio.UserRoleId;
import com.l.erp.authservice.repositorios.RoleRepository;
import com.l.erp.authservice.repositorios.UserAccountRepository;
import com.l.erp.authservice.repositorios.UserRoleRepository;
import com.l.erp.authservice.services.AttributionsService;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AttributionsController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import({AttributionsService.class, ObjectMapperConfig.class})
class AttributionsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private com.l.erp.authservice.services.RolesService rolesService;

    @MockitoBean
    private UserAccountRepository userAccountRepository;

    @MockitoBean
    private RoleRepository roleRepository;

    @MockitoBean
    private UserRoleRepository userRoleRepository;

    @MockitoBean
    private AuditService auditService;

    @Test
    @WithMockUser(authorities = "USER_READ")
    void shouldDenyAccessWithoutAppOwnerRole() throws Exception {
        UUID userId = UUID.randomUUID();

        mockMvc.perform(get("/auth/users/{userId}/roles", userId))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(authorities = {"USER_READ", "ROLE_APP_OWNER"})
    void shouldGetRolesByUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(1L);
        tenant.setName("Empresa X");

        Role role = new Role();
        role.setId(roleId);
        role.setName("GESTOR");
        role.setTenant(tenant);
        role.setCreatedDate(Instant.now());
        role.setCreatedBy("seed");

        UserRole userRole = new UserRole();
        userRole.setId(new UserRoleId(1L, userId, roleId));
        userRole.setRole(role);

        UserAccount user = new UserAccount();
        user.setId(userId);

        when(userAccountRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleRepository.findAllByUserId(userId)).thenReturn(List.of(userRole));

        mockMvc.perform(get("/auth/users/{userId}/roles", userId))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("GESTOR"));
    }

    @Test
    @WithMockUser(authorities = {"USER_READ", "ROLE_APP_OWNER"})
    void shouldGetRolesByUserNotFound() throws Exception {
        UUID userId = UUID.randomUUID();

        when(userAccountRepository.findById(userId)).thenReturn(Optional.empty());

        mockMvc.perform(get("/auth/users/{userId}/roles", userId))
                .andDo(print())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Erro de Negócio"));
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(1L);

        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setTenant(tenant);

        Role role = new Role();
        role.setId(roleId);
        role.setName("GESTOR");
        role.setTenant(tenant);

        UserRole savedUr = new UserRole();
        savedUr.setId(new UserRoleId(1L, userId, roleId));

        UserRoleRequestDTO request = new UserRoleRequestDTO(userId, List.of(roleId));

        when(userAccountRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleRepository.findAllByUserId(userId)).thenReturn(List.of());
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));
        when(userRoleRepository.save(any(UserRole.class))).thenReturn(savedUr);

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(UUID.randomUUID(), "test@test.com"));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andDo(print())
                    .andExpect(status().isOk());
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUserBlockOwnerSelfDemotionViaSync() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID ownerRoleId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(1L);

        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setTenant(tenant);

        Role ownerRole = new Role();
        ownerRole.setId(ownerRoleId);
        ownerRole.setName(Constants.OWNER_ROLE_NAME);
        ownerRole.setTenant(tenant);

        UserRole existingOwnerUr = new UserRole();
        existingOwnerUr.setId(new UserRoleId(1L, userId, ownerRoleId));
        existingOwnerUr.setRole(ownerRole);

        // Sync sem a role de proprietário na lista => o laço de remoção tentaria excluí-la.
        UserRoleRequestDTO request = new UserRoleRequestDTO(userId, List.of());

        when(userAccountRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleRepository.findAllByUserId(userId)).thenReturn(List.of(existingOwnerUr));

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(userId, "test@test.com"));
            utils.when(SecurityUtils::getCurrentUserId)
                    .thenReturn(Optional.of(userId));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(Constants.OWNER_ROLE_AUTO_REMOCAO));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUserBlockSelfPromotion() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID ownerRoleId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(1L);

        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setTenant(tenant);

        Role ownerRole = new Role();
        ownerRole.setId(ownerRoleId);
        ownerRole.setName(Constants.OWNER_ROLE_NAME);
        ownerRole.setTenant(tenant);

        // Usuário sem a role de proprietário tentando se auto-conceder a role PROPRIETARIO.
        UserRoleRequestDTO request = new UserRoleRequestDTO(userId, List.of(ownerRoleId));

        when(userAccountRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleRepository.findAllByUserId(userId)).thenReturn(List.of());
        when(roleRepository.findById(ownerRoleId)).thenReturn(Optional.of(ownerRole));
        when(userRoleRepository.existsByUserAndRole(userId, ownerRoleId)).thenReturn(false);

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(userId, "test@test.com"));
            utils.when(SecurityUtils::getCurrentUserId)
                    .thenReturn(Optional.of(userId));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andDo(print())
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.message").value(Constants.OWNER_ROLE_CONCESSAO_NAO_AUTORIZADA));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUserMismatch() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID differentUserId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        UserRoleRequestDTO request = new UserRoleRequestDTO(differentUserId, List.of(roleId));

        mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andDo(print())
                .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUserNotFound() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        UserRoleRequestDTO request = new UserRoleRequestDTO(userId, List.of(roleId));

        when(userAccountRepository.findById(userId)).thenReturn(Optional.empty());

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(UUID.randomUUID(), "test@test.com"));

            mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andDo(print())
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.error").value("Erro de Negócio"));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldAssignRolesToUserCrossTenantError() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        Tenant tenantA = new Tenant();
        tenantA.setId(1L);

        Tenant tenantB = new Tenant();
        tenantB.setId(2L);

        UserAccount user = new UserAccount();
        user.setId(userId);
        user.setTenant(tenantA);

        Role role = new Role();
        role.setId(roleId);
        role.setName("GESTOR");
        role.setTenant(tenantB);

        UserRoleRequestDTO request = new UserRoleRequestDTO(userId, List.of(roleId));

        when(userAccountRepository.findById(userId)).thenReturn(Optional.of(user));
        when(userRoleRepository.findAllByUserId(userId)).thenReturn(List.of());
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(UUID.randomUUID(), "test@test.com"));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(post("/auth/users/{userId}/roles", userId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("Erro de Negócio"));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldRemoveRoleFromUser() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        Role role = new Role();
        role.setId(roleId);
        role.setName("GESTOR");

        when(userRoleRepository.existsByUserAndRole(userId, roleId)).thenReturn(true);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(role));

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(UUID.randomUUID(), "test@test.com"));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(delete("/auth/users/{userId}/roles/{roleId}", userId, roleId))
                    .andDo(print())
                    .andExpect(status().isNoContent());
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldRemoveRoleFromUserBlockSelfDemotion() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        Role ownerRole = new Role();
        ownerRole.setId(roleId);
        ownerRole.setName(Constants.OWNER_ROLE_NAME);

        when(userRoleRepository.existsByUserAndRole(userId, roleId)).thenReturn(true);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(ownerRole));

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(userId, "test@test.com"));
            utils.when(SecurityUtils::getCurrentUserId)
                    .thenReturn(Optional.of(userId));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(delete("/auth/users/{userId}/roles/{roleId}", userId, roleId))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(Constants.OWNER_ROLE_AUTO_REMOCAO));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldRemoveRoleFromUserBlockLastOwner() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();
        UUID callerId = UUID.randomUUID();

        Tenant tenant = new Tenant();
        tenant.setId(1L);

        Role ownerRole = new Role();
        ownerRole.setId(roleId);
        ownerRole.setName(Constants.OWNER_ROLE_NAME);
        ownerRole.setTenant(tenant);

        when(userRoleRepository.existsByUserAndRole(userId, roleId)).thenReturn(true);
        when(roleRepository.findById(roleId)).thenReturn(Optional.of(ownerRole));
        when(userRoleRepository.countDistinctUsersByTenantIdAndRoleName(1L, Constants.OWNER_ROLE_NAME))
                .thenReturn(1L);

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(callerId, "test@test.com"));
            utils.when(SecurityUtils::getCurrentUserId)
                    .thenReturn(Optional.of(callerId));
            utils.when(() -> SecurityUtils.getCorrelationIdFromRequest(any()))
                    .thenReturn(UUID.randomUUID());

            mockMvc.perform(delete("/auth/users/{userId}/roles/{roleId}", userId, roleId))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.message").value(Constants.OWNER_ROLE_ULTIMO_PROPRIETARIO));
        }
    }

    @Test
    @WithMockUser(authorities = {"USER_UPDATE", "ROLE_APP_OWNER"})
    void shouldRemoveRoleFromUserNotFound() throws Exception {
        UUID userId = UUID.randomUUID();
        UUID roleId = UUID.randomUUID();

        when(userRoleRepository.existsByUserAndRole(userId, roleId)).thenReturn(false);

        try (MockedStatic<SecurityUtils> utils = Mockito.mockStatic(SecurityUtils.class)) {
            utils.when(SecurityUtils::getCurrentUserInfo)
                    .thenReturn(new CurrentUser(UUID.randomUUID(), "test@test.com"));

            mockMvc.perform(delete("/auth/users/{userId}/roles/{roleId}", userId, roleId))
                    .andDo(print())
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.error").value("Erro de Negócio"));
        }
    }
}
