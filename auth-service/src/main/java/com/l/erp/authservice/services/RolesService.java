package com.l.erp.authservice.services;

import com.l.erp.authservice.api.dto.CurrentUser;
import com.l.erp.authservice.api.dto.PermissionDTO;
import com.l.erp.authservice.api.dto.RoleDTO;
import com.l.erp.authservice.api.dto.lists.RoleSearchFilterDTO;
import com.l.erp.authservice.api.mappers.RoleMapper;
import com.l.erp.authservice.dominio.Permission;
import com.l.erp.authservice.dominio.Role;
import com.l.erp.authservice.dominio.RolePermission;
import com.l.erp.authservice.dominio.RolePermissionId;
import com.l.erp.authservice.dominio.Tenant;
import com.l.erp.authservice.repositorios.PermissionRepository;
import com.l.erp.authservice.repositorios.RolePermissionRepository;
import com.l.erp.authservice.repositorios.RoleRepository;
import com.l.erp.authservice.repositorios.TenantRepository;
import com.l.erp.authservice.repositorios.UserRoleRepository;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.common.util.Constants;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.authservice.infra.config.Roles;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class RolesService {
    private final Logger logger = LoggerFactory.getLogger(RolesService.class);

    private final RoleRepository roleRepository;
    private final PermissionRepository permissionRepository;
    private final RolePermissionRepository rolePermissionRepository;
    private final TenantRepository tenantRepository;
    private final RoleMapper roleMapper;
    private final AuditService auditService;
    private final UserRoleRepository userRoleRepository;
    private final RolesService self;

    public RolesService(
            RoleRepository roleRepository,
            PermissionRepository permissionRepository,
            RolePermissionRepository rolePermissionRepository,
            TenantRepository tenantRepository,
            RoleMapper roleMapper,
            AuditService auditService,
            UserRoleRepository userRoleRepository,
            @Lazy RolesService self
            ) {
        this.roleRepository = roleRepository;
        this.permissionRepository = permissionRepository;
        this.rolePermissionRepository = rolePermissionRepository;
        this.tenantRepository = tenantRepository;
        this.roleMapper = roleMapper;
        this.auditService = auditService;
        this.userRoleRepository = userRoleRepository;
        this.self = self;
    }

    /**
     *
     * @return lista de todas as roles
     */
    public List<RoleDTO> getAllRoles() {
        logger.debug("Recuperando a Lista de Roles");
        // 7.11 (spec/auditoria/auditoria.md): cap defensivo em vez de findAll() puro — tabela é pequena
        // por natureza (impacto baixo), mas nada impede crescer sem controle. Já existe listagem
        // paginada de verdade em GET /auth/roles/pages; esse endpoint mantém o contrato de List
        // (dropdowns/picklists), só deixa de ser ilimitado.
        List<Role> roles = roleRepository.findAll(org.springframework.data.domain.PageRequest.of(0, 500)).getContent();
        return roleMapper.toRoleDTOs(roles);
    }

    public Page<RoleDTO> getAllRoles(Pageable pageable) {
        logger.debug("Recuperando a Lista de Roles Paginada");
        return roleRepository.findAll(pageable).map(roleMapper :: toRoleDTO);
    }

    /**
     * Searches for roles using the specified filter criteria and pagination information.
     *
     * @param filter   the filter object containing criteria for the search.
     * @param pageable the pagination information specifying page size and index.
     * @return a paginated list of roles matching the filter criteria.
     */
    public Page<RoleDTO> searchRoles(RoleSearchFilterDTO filter, Pageable pageable) {
        logger.debug("Buscando Roles Paginadas com Filtros");
        return roleRepository.findWithFilters(filter, pageable).map(roleMapper :: toRoleDTO);
    }

    /**
     * Cria uma Role
     * @param roleDTO Role a ser criada
     * @return Role criada
     */
    @Transactional
    public RoleDTO createRole(RoleDTO roleDTO) {
        logger.debug("Criando nova Role: {} para o Tenant: {}", roleDTO.name(), roleDTO.tenantId());

        // Verifica se a role já existe para este tenant
        if (roleRepository.findByNameAndTenant_Id(roleDTO.name(), roleDTO.tenantId()).isPresent()) {
            throw new BusinessException("Já existe uma Role com este nome neste Tenant", HttpStatus.BAD_REQUEST);
        }

        Tenant tenant = tenantRepository.findById(roleDTO.tenantId())
                .orElseThrow(() -> new BusinessException("Tenant não encontrado", HttpStatus.BAD_REQUEST));

        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();
        String createdBy = Optional.of(currentUser).map(CurrentUser::email)
                .orElseThrow(() -> new BusinessException("Usuário não Autenticado",HttpStatus.UNAUTHORIZED));
        Role role = new Role();
        role.setName(roleDTO.name());
        role.setTenant(tenant);
        role.setCreatedBy(createdBy);
        role.setCreatedDate(Instant.now());
        role.setDescricao(roleDTO.descricao());

        Role saved = roleRepository.save(role);


        UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.ROLE_CREATION,
                Constants.ROLE,
                saved.getId(), Constants.SUCCESS,
                null, correlationId);


        return roleMapper.toRoleDTO(saved);
    }

    /**
     *
     * @param roleId RoleId
     * @param permissionId PermissionId
     * @param tenantId Tenant_Id
     */
    @Transactional
    public void addPermissionToRoleAndTenant(UUID roleId, UUID permissionId, Long tenantId) {
        logger.debug("Vinculando Permissao: {} a Role: {}", permissionId, roleId);

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.BAD_REQUEST));

        Permission permission = permissionRepository.findById(permissionId)
                .orElseThrow(() -> new BusinessException("Permissão não encontrada", HttpStatus.BAD_REQUEST));

        // Segregação de escopo: permissão PLATFORM (ex.: REPASSE_EXECUTE) só pode ser concedida por quem
        // tem PLATFORM_PERMISSION_ASSIGN (admin Syax). Owner de tenant nunca a tem → 403. Bloqueia o portal
        // de tenant de auto-conceder permissões de plataforma, mesmo chamando a API direto.
        if ("PLATFORM".equalsIgnoreCase(permission.getScope())
                && !actorHoldsPermission("PLATFORM_PERMISSION_ASSIGN")) {
            throw new BusinessException(
                    "Permissão de escopo PLATFORM só pode ser concedida por um administrador da plataforma",
                    HttpStatus.FORBIDDEN);
        }

        tenantRepository.findById(tenantId)
                .orElseThrow(() -> new BusinessException("Tenant não encontrado", HttpStatus.BAD_REQUEST));

        // Verifica se a associação já existe através da chave composta
        if (rolePermissionRepository.existsByRoleAndPermission(roleId, permissionId)) {
            throw new BusinessException("A Role já possui esta permissão vinculada", HttpStatus.BAD_REQUEST);
        }

        RolePermission rolePermission = new RolePermission();

        // Define a Chave Composta
        rolePermission.setId(new RolePermissionId(roleId, permissionId));

        rolePermission.setRole(role);
        rolePermission.setPermission(permission);
        // Associa o Tenant com base na Role
        rolePermission.setTenant(role.getTenant());

        RolePermission updated = rolePermissionRepository.save(rolePermission);


        // Pegando o Correlation ID da requisição
        UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.ROLE_PERMISSION_CREATION,
                 Constants.ROLE_PERMISSION,
                updated.getId().getRoleId(), Constants.SUCCESS,
                null, correlationId);

    }

    /** True se o ator autenticado possui a permissão {@code code} (via suas roles). */
    private boolean actorHoldsPermission(String code) {
        return actorPermissionCodes().contains(code.toUpperCase());
    }

    /** Códigos (maiúsculos) de todas as permissões efetivas do ator, via suas roles. */
    private Set<String> actorPermissionCodes() {
        UUID userId = SecurityUtils.getCurrentUserId().orElse(null);
        if (userId == null) {
            return Set.of();
        }
        return userRoleRepository.findAllByUserId(userId).stream()
                .flatMap(ur -> rolePermissionRepository.findAllByRoleId(ur.getRole().getId()).stream())
                .map(rp -> rp.getPermission().getCode().toUpperCase())
                .collect(Collectors.toSet());
    }

    private boolean actorIsAppOwner() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> Roles.APP_OWNER.equals(a.getAuthority()));
    }

    public List<Permission> getPermissionsByRoleId(UUID roleId) {
        return rolePermissionRepository.findAllByRoleId(roleId)
                .stream()
                .map(RolePermission::getPermission)
                .toList();
    }

    /**
     * Retorna todas as Permissões associadas a uma Role específica
     */
    public List<PermissionDTO> getPermissionsByRole(UUID roleId) {
        logger.debug("Buscando permissões da Role: {}", roleId);

        // Garante que a role existe
        roleRepository.findById(roleId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.NOT_FOUND));

        return rolePermissionRepository.findAllByRoleId(roleId).stream()
                .map(rp -> new PermissionDTO(
                        rp.getPermission().getId(),
                        rp.getPermission().getCode(),
                        rp.getPermission().getDomain(),
                        rp.getPermission().getScope(),
                        rp.getPermission().getDescription(),
                        rp.getPermission().getCreatedDate(),
                        rp.getPermission().getCreatedBy(),
                        rp.getPermission().getLastUpdateDate(),
                        rp.getPermission().getLastUpdatedBy()
                ))
                .toList();
    }

    /**
     * Vincula uma lista de Permissões a uma Role
     */
    @Transactional
    public void assignPermissionsToRole(UUID roleId, List<UUID> permissionIds) {
        logger.debug("Atribuindo {} permissões para a Role: {}", permissionIds.size(), roleId);

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.NOT_FOUND));

        // Para evitar duplicidade complexa, na UI de "Atribuição em Lote",
        // costuma-se remover as antigas e inserir as novas,
        // mas vamos fazer de forma mais inteligente: inserindo apenas as novas.

        for (UUID permissionId : permissionIds) {

            // Criamos a chave composta
            RolePermissionId compositeId = new RolePermissionId(roleId, permissionId);

            if (!rolePermissionRepository.existsById(compositeId)) {

                Permission permission = permissionRepository.findById(permissionId)
                        .orElseThrow(() -> new BusinessException("Permissão ID " + permissionId + " não encontrada", HttpStatus.NOT_FOUND));

                RolePermission rp = new RolePermission();
                rp.setId(compositeId);
                rp.setRole(role);
                rp.setPermission(permission);
                rp.setTenant(role.getTenant()); // Herda o tenant da Role

                RolePermission saved = rolePermissionRepository.save(rp);

                UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
                auditService.logAuditEvent(Constants.ROLE_PERMISSION_ASSIGNMENT,
                        Constants.ROLE_PERMISSION,
                        saved.getId().getRoleId(), Constants.SUCCESS,
                        null, correlationId);

            }
        }
    }

    /**
     * Remove uma permissão específica de uma Role
     */
    @Transactional
    public void removePermissionFromRole(UUID roleId, UUID permissionId) {
        logger.debug("Removendo permissão {} da Role {}", permissionId, roleId);

        if (!rolePermissionRepository.existsByRoleAndPermission(roleId, permissionId)) {
            throw new BusinessException("O vínculo entre esta Role e Permissão não existe", HttpStatus.BAD_REQUEST);
        }

        rolePermissionRepository.deleteByRoleAndPermission(roleId, permissionId);


        // Pegando o Correlation ID da requisição
        UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.ROLE_PERMISSION_DELETE,
                Constants.ROLE_PERMISSION,
                permissionId, Constants.SUCCESS,
                null, correlationId);

    }

    /**
     * Atualiza nome e descrição de uma Role existente.
     *
     * @param roleId  ID da Role a ser atualizada
     * @param roleDTO Novo nome/descrição
     * @return Role atualizada
     */
    @Transactional
    public RoleDTO updateRole(UUID roleId, RoleDTO roleDTO) {
        logger.debug("Atualizando Role ID: {}", roleId);

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.NOT_FOUND));

        roleRepository.findByNameAndTenant_Id(roleDTO.name(), role.getTenant().getId())
                .filter(existing -> !existing.getId().equals(roleId))
                .ifPresent(existing -> {
                    throw new BusinessException("Já existe uma Role com este nome neste Tenant", HttpStatus.BAD_REQUEST);
                });

        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();
        String updatedBy = Optional.of(currentUser).map(CurrentUser::email)
                .orElseThrow(() -> new BusinessException("Usuário não Autenticado", HttpStatus.UNAUTHORIZED));

        role.setName(roleDTO.name());
        role.setDescricao(roleDTO.descricao());
        role.setLastUpdateBy(updatedBy);
        role.setLastUpdateDate(Instant.now());

        Role saved = roleRepository.save(role);

        UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.ROLE_UPDATE,
                Constants.ROLE,
                saved.getId(), Constants.SUCCESS,
                null, correlationId);

        return roleMapper.toRoleDTO(saved);
    }

    /**
     * Deleta uma Role fisicamente do banco de dados
     *
     * @param roleId ID da Role a ser deletada
     */
    @Transactional
    public void deleteRole(UUID roleId) {
        logger.debug("Deletando Role ID: {}", roleId);

        Role role = roleRepository.findById(roleId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.NOT_FOUND));

        // OBS: Se a Role tiver vinculada a Usuários (user_role) ou Permissões (role_permission),
        // O banco de dados pode estourar erro de restrição de chave estrangeira dependendo de como as constraints foram feitas.
        // O ideal seria limpar os vínculos antes, ou ter "ON DELETE CASCADE" no banco.

        // Estratégia de Bloqueio: Verifica se a role está atrelada a alguma Permissão
        if (rolePermissionRepository.existsByRoleId(roleId)) {
            throw new BusinessException("Não é possível excluir esta Role pois ela possui permissões associadas. Desvincule as permissões antes de excluí-la.", HttpStatus.BAD_REQUEST);
        }

        // Estratégia de Bloqueio: Verifica se a role está atrelada a algum Usuário
        if (userRoleRepository.existsByRoleId(roleId)) {
            throw new BusinessException("Não é possível excluir esta Role pois ela está vinculada a um ou mais Usuários. Remova o acesso dos usuários antes de excluí-la.", HttpStatus.BAD_REQUEST);
        }

        roleRepository.delete(role);

        UUID correlationId = SecurityUtils.getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.ROLE_DELETE,
                Constants.ROLE,
                roleId, Constants.SUCCESS,
                null, correlationId);
    }

    // ==========================================================================
    // Tenant-scoped (portal do tenant) — derivam o tenant do header X-Tenant-Id.
    // Reusam a lógica das chamadas admin; só garantem que tudo pertence ao tenant.
    // ==========================================================================

    /** Lista paginada de roles do tenant (com filtro por nome). */
    public Page<RoleDTO> searchRolesByTenant(RoleSearchFilterDTO filter, Pageable pageable, Long tenantId) {
        return roleRepository.findWithFiltersAndTenant(filter, tenantId, pageable).map(roleMapper::toRoleDTO);
    }

    /** Todas as roles do tenant (sem paginação) — para dropdowns/picklists. */
    public List<RoleDTO> getRolesByTenant(Long tenantId) {
        return roleMapper.toRoleDTOs(roleRepository.findByTenantId(tenantId));
    }

    /** Cria role forçando o tenant do header (ignora qualquer tenantId vindo do body). */
    @Transactional
    public RoleDTO createRoleForTenant(RoleDTO roleDTO, Long tenantId) {
        RoleDTO scoped = new RoleDTO(null, roleDTO.name(), tenantId, null, null, null, null, roleDTO.descricao());
        return self.createRole(scoped);
    }

    /** Deleta role garantindo que ela é do tenant. */
    @Transactional
    public void deleteRoleForTenant(UUID roleId, Long tenantId) {
        assertRoleInTenant(roleId, tenantId);
        self.deleteRole(roleId);
    }

    /** Atualiza role garantindo que ela é do tenant. */
    @Transactional
    public RoleDTO updateRoleForTenant(UUID roleId, RoleDTO roleDTO, Long tenantId) {
        assertRoleInTenant(roleId, tenantId);
        return self.updateRole(roleId, roleDTO);
    }

    public List<PermissionDTO> getPermissionsByRoleForTenant(UUID roleId, Long tenantId) {
        assertRoleInTenant(roleId, tenantId);
        return getPermissionsByRole(roleId);
    }

    @Transactional
    public void assignPermissionsToRoleForTenant(UUID roleId, List<UUID> permissionIds, Long tenantId) {
        assertRoleInTenant(roleId, tenantId);
        // Teto de delegação: ninguém concede o que não tem (APP_OWNER isento).
        Set<String> permissoesDoAtor = actorIsAppOwner() ? null : actorPermissionCodes();
        // Bloqueio de escopo: o portal do tenant nunca atribui permissão PLATFORM.
        for (UUID permissionId : permissionIds) {
            Permission permission = permissionRepository.findById(permissionId)
                    .orElseThrow(() -> new BusinessException("Permissão ID " + permissionId + " não encontrada", HttpStatus.NOT_FOUND));
            if ("PLATFORM".equalsIgnoreCase(permission.getScope())) {
                throw new BusinessException("Permissão de escopo PLATFORM não pode ser atribuída neste portal", HttpStatus.FORBIDDEN);
            }
            if (permissoesDoAtor != null && !permissoesDoAtor.contains(permission.getCode().toUpperCase())) {
                throw new BusinessException(Constants.PERMISSAO_DELEGACAO_ACIMA_DO_TETO, HttpStatus.FORBIDDEN);
            }
        }
        self.assignPermissionsToRole(roleId, permissionIds);
    }

    /**
     * Teto de delegação na atribuição de perfis: nenhum perfil <b>novo</b> para o usuário pode ter permissão
     * que o ator não possui (APP_OWNER isento). Os que ele já tem passam, pois o front reenvia a lista completa.
     */
    public void assertRolesDentroDoTeto(UUID userId, List<UUID> roleIds) {
        if (actorIsAppOwner()) {
            return;
        }
        Set<UUID> atuais = userRoleRepository.findAllByUserId(userId).stream()
                .map(ur -> ur.getRole().getId())
                .collect(Collectors.toSet());
        Set<String> permissoesDoAtor = actorPermissionCodes();
        boolean acimaDoTeto = roleIds.stream()
                .filter(roleId -> !atuais.contains(roleId))
                .flatMap(roleId -> rolePermissionRepository.findAllByRoleId(roleId).stream())
                .anyMatch(rp -> !permissoesDoAtor.contains(rp.getPermission().getCode().toUpperCase()));
        if (acimaDoTeto) {
            throw new BusinessException(Constants.PERMISSAO_DELEGACAO_ACIMA_DO_TETO, HttpStatus.FORBIDDEN);
        }
    }

    @Transactional
    public void removePermissionFromRoleForTenant(UUID roleId, UUID permissionId, Long tenantId) {
        assertRoleInTenant(roleId, tenantId);
        self.removePermissionFromRole(roleId, permissionId);
    }

    /** Garante que a role existe e pertence ao tenant; 404 caso contrário (não vaza existência cross-tenant). */
    private void assertRoleInTenant(UUID roleId, Long tenantId) {
        roleRepository.findByIdAndTenantId(roleId, tenantId)
                .orElseThrow(() -> new BusinessException(Constants.ROLE_NOT_FOUND, HttpStatus.NOT_FOUND));
    }
}
