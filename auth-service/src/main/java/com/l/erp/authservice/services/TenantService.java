package com.l.erp.authservice.services;

import com.l.erp.authservice.api.dto.CurrentUser;
import com.l.erp.authservice.api.dto.TenantDTO;
import com.l.erp.authservice.api.dto.TenantProfileDTO;
import com.l.erp.authservice.api.mappers.AuthMapper;
import com.l.erp.authservice.dominio.Tenant;
import com.l.erp.authservice.dominio.enumerators.EnumTenantStatus;
import com.l.erp.authservice.infra.client.CadastroServiceClient;
import com.l.erp.authservice.repositorios.TenantRepository;
import com.l.erp.authservice.services.audit.AuditService;
import com.l.erp.common.util.Constants;
import com.l.erp.authservice.util.SecurityUtils;
import com.l.erp.common.util.HtmlSanitizerUtil;
import com.l.erp.common.exception.custom.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

import static com.l.erp.authservice.util.SecurityUtils.getCorrelationIdFromRequest;
import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
public class TenantService {

    private final Logger logger = LoggerFactory.getLogger(TenantService.class);
    private static final String ENTITY_NAME = "Tenant";

    private final TenantRepository tenantRepository;

    private final AuditService auditService;

    private final AuthMapper authMapper;

    private final CadastroServiceClient cadastroServiceClient;

    public TenantService(TenantRepository tenantRepository,
                         AuditService auditService,
                         AuthMapper authMapper,
                         CadastroServiceClient cadastroServiceClient) {
        this.tenantRepository = tenantRepository;
        this.auditService = auditService;
        this.authMapper = authMapper;
        this.cadastroServiceClient = cadastroServiceClient;
    }

    /**
     * Cria um novo tenant
     * @param tenantDTO tenant a ser criado
     * @return dado criado
     */
    public TenantDTO createTenant(TenantDTO tenantDTO){
        logger.debug("Creating Tenant : {}", tenantDTO);
        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();

        Tenant tenant = authMapper.toTenant(tenantDTO);
        tenant.setStatus(EnumTenantStatus.PENDENTE);
        tenant.setCreationDate(Instant.now());
        tenant.setCreatedBy(currentUser.email());
        Tenant tenantSaved = tenantRepository.save(tenant);
        // Fase 4 (spec/estabelecimentos-filiais.md §6): onboarding síncrono — cria a Pessoa
        // própria do tenant + matriz proprio=true no cadastro-service. Falha aqui propaga
        // (BusinessException) e reverte a criação do tenant pro chamador.
        cadastroServiceClient.provisionarPessoaPropria(tenantSaved, currentUser.id());
        UUID correlationId = getCorrelationIdFromRequest(logger);
        auditService.logAuditEvent(Constants.TENANT_CREATION, Constants.TENANT, null, Constants.SUCCESS, "{}",correlationId);
        return sanitizeDto(authMapper.toTenantDTO(tenantSaved));

    }

    /**
     * Retorna todos os tenants cadastrados
     *
     * @return lista de tenants
     */
    public Page<TenantDTO> getAllTenants(Pageable pageable){
        logger.debug("REST request to get all Tenants");
        Page<Tenant> tenants = tenantRepository.findAll(pageable);
        return tenants.map(authMapper::toTenantDTO);
    }

    /**
     * Retorna todos os tenants cadastrados e ativos
     *
     * @return lista de tenants
     */
    public Page<TenantDTO> getAllActiveTenants(Pageable pageable){
        logger.debug("REST request to get all Tenants using a Pageable");
        Page<Tenant> tenants = tenantRepository.findAllByStatusIs(EnumTenantStatus.ATIVO,pageable);
        return tenants.map(authMapper::toTenantDTO);
    }

    /**
     * Retrieves a tenant by its unique identifier.
     *
     * @param tenantId the unique identifier of the tenant to retrieve
     * @return a TenantDTO object representing the tenant with the specified ID
     * @throws ResponseStatusException if the tenant is not found
     */
    public TenantDTO getTenantById(Long tenantId) {
        logger.debug("REST request to get Tenant : {}", tenantId);
        return authMapper.toTenantDTO(
                tenantRepository.findById(tenantId)
                        .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND))
        );
    }

    /**
     * Retrieves the tenant profile based on the provided tenant ID.
     *
     * @param tenantId the unique identifier of the tenant whose profile is to be retrieved
     * @return a {@code TenantProfileDTO} containing details of the tenant, including ID, name, CNPJ,
     *         email, status, trial start date, and trial expiration date
     * @throws ResponseStatusException if the tenant is not found in the repository
     */
    public TenantProfileDTO getTenantProfile(Long tenantId) {
        Tenant t = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));
        return new TenantProfileDTO(
                t.getId(), t.getName(), t.getCnpj(), t.getEmail(),
                t.getStatus().name(), t.getTrialStartedAt(), t.getTrialExpiresAt(), t.getPlanType());
    }

    /**
     * Updates an existing tenant with provided details. The method validates whether the tenant can
     * be updated based on its current status and performs necessary operations to save the updated tenant information.
     *
     * @param tenantDTO The data transfer object containing updated tenant details.
     * @return A TenantDTO object reflecting the updated tenant details.
     * @throws ResponseStatusException If the tenant with the provided ID is not found.
     * @throws BusinessException If attempting to update a tenant in a canceled state or if a data integrity
     *                            violation occurs (e.g., duplicate records).
     */
    public TenantDTO updateTenant(TenantDTO tenantDTO) {
        logger.debug("REST request to update Tenant : {}", tenantDTO);
        UUID correlationId = getCorrelationIdFromRequest(logger);
        Tenant oldTenant = tenantRepository.findById(tenantDTO.id())
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));

        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();

        if(!Objects.equals(oldTenant.getStatus(), EnumTenantStatus.CANCELADO)){
            try{
                Tenant tenant = authMapper.toTenant(tenantDTO);
                tenant.setUpdateDate(Instant.now());
                tenant.setLastUpdatedBy(currentUser.email());
                Tenant saved = tenantRepository.save(tenant);

                auditService.logAuditEvent(Constants.TENANT_UPDATE, Constants.TENANT, null, Constants.SUCCESS, "{}",correlationId);
                return authMapper.toTenantDTO(saved);
            }catch (DataIntegrityViolationException error){
                logger.error("error:{}", String.valueOf(error));
                auditService.logAuditEvent(Constants.TENANT_UPDATE, Constants.TENANT, null, Constants.ERROR, "{Erro: Registro em duplicidade}",correlationId);
                throw new BusinessException(ENTITY_NAME + " : Registro em duplicidade",BAD_REQUEST);
            }
        }else{
            auditService.logAuditEvent(Constants.TENANT_UPDATE, Constants.TENANT, null, Constants.ERROR, "{Erro: Não é possível atualizar um Tenant Cancelado}",correlationId);
            throw new BusinessException(ENTITY_NAME + " : Não é possível atualizar um Tenant Cancelado",BAD_REQUEST);
        }
    }

    /**
     * Sanitizes the fields of a given TenantDTO object to prevent security issues such as XSS
     * by cleaning potentially unsafe characters from text fields.
     *
     * @param dto the TenantDTO object to be sanitized
     * @return a new TenantDTO object with sanitized field values
     */
    private TenantDTO sanitizeDto(TenantDTO dto) {
        return new TenantDTO(
            dto.id(),
            HtmlSanitizerUtil.sanitizePlainText(dto.name()),
            dto.cnpj(),
            dto.status(),
            HtmlSanitizerUtil.sanitizePlainText(dto.slug()),
            HtmlSanitizerUtil.sanitizePlainText(dto.nomeFantasia()),
            HtmlSanitizerUtil.sanitizePlainText(dto.inscricaoEstadual()),
            HtmlSanitizerUtil.sanitizePlainText(dto.email()),
            HtmlSanitizerUtil.sanitizePlainText(dto.telefone()),
            HtmlSanitizerUtil.sanitizePlainText(dto.logradouro()),
            HtmlSanitizerUtil.sanitizePlainText(dto.numero()),
            HtmlSanitizerUtil.sanitizePlainText(dto.complemento()),
            HtmlSanitizerUtil.sanitizePlainText(dto.bairro()),
            HtmlSanitizerUtil.sanitizePlainText(dto.cidade()),
            HtmlSanitizerUtil.sanitizePlainText(dto.uf()),
            HtmlSanitizerUtil.sanitizePlainText(dto.cep()),
            HtmlSanitizerUtil.sanitizePlainText(dto.ibgeCodigo()),
            dto.creationDate(),
            HtmlSanitizerUtil.sanitizePlainText(dto.createdBy()),
            dto.updateDate(),
            HtmlSanitizerUtil.sanitizePlainText(dto.lastUpdatedBy())
        );
    }

    /**
     * Ativa a assinatura de um tenant a partir do evento {@code billing.subscription.activated}.
     * Executado fora de contexto HTTP/segurança (consumer Kafka) — não usa SecurityUtils.
     * Idempotente: republicações do evento (renovações) não geram efeito nem auditoria duplicada
     * quando o tenant já está ATIVO com o mesmo plano.
     *
     * @param tenantId tenant a ativar
     * @param planType tipo de plano contratado (pode ser nulo)
     * @param asaasSubscriptionId id da assinatura no Asaas (pode ser nulo)
     */
    @Transactional
    public void activateSubscription(Long tenantId, String planType, String asaasSubscriptionId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));

        boolean jaAtivoNoMesmoPlano = EnumTenantStatus.ATIVO.equals(tenant.getStatus())
                && Objects.equals(tenant.getPlanType(), planType)
                && Objects.equals(tenant.getAsaasSubscriptionId(), asaasSubscriptionId);
        if (jaAtivoNoMesmoPlano) {
            logger.info("Tenant {} já ATIVO no plano {} — evento de ativação ignorado (renovação)", tenantId, planType);
            return;
        }

        tenant.setStatus(EnumTenantStatus.ATIVO);
        tenant.setPlanType(planType);
        tenant.setAsaasSubscriptionId(asaasSubscriptionId);
        tenant.setUpdateDate(Instant.now());
        tenant.setLastUpdatedBy(Constants.SYSTEM);
        tenantRepository.save(tenant);

        auditService.logAuditEventWithActor(
                Constants.TENANT_SUBSCRIPTION_ACTIVATED, Constants.SYSTEM_ACTOR_ID, Constants.TENANT, null,
                Constants.SUCCESS,
                "{\"tenantId\":" + tenantId + ",\"planType\":\"" + (planType != null ? planType : "") + "\"}",
                UUID.randomUUID());

        logger.info("Tenant {} ativado via assinatura — planType={} asaasSubscriptionId={}",
                tenantId, planType, asaasSubscriptionId);
    }

    /**
     * Propaga o estado do billing (Fase 7) para o acesso do tenant. Consumido de
     * {@code billing.subscription.suspended}/{@code .cancelled}. Idempotente: não reabre um
     * tenant CANCELADO e ignora se já está no status alvo.
     */
    public void applyBillingStatus(Long tenantId, EnumTenantStatus newStatus) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));

        if (Objects.equals(tenant.getStatus(), newStatus)) {
            logger.info("Tenant {} já em {} — evento de billing ignorado", tenantId, newStatus);
            return;
        }
        if (EnumTenantStatus.CANCELADO.equals(tenant.getStatus())) {
            logger.info("Tenant {} já CANCELADO — não rebaixa para {}", tenantId, newStatus);
            return;
        }

        tenant.setStatus(newStatus);
        tenant.setUpdateDate(Instant.now());
        tenant.setLastUpdatedBy(Constants.SYSTEM);
        tenantRepository.save(tenant);

        auditService.logAuditEventWithActor(
                "TENANT_BILLING_" + newStatus.name(), Constants.SYSTEM_ACTOR_ID, Constants.TENANT, null,
                Constants.SUCCESS, "{\"tenantId\":" + tenantId + "}", UUID.randomUUID());

        logger.info("Tenant {} atualizado para {} via billing", tenantId, newStatus);
    }

    /**
     * Updates the status of a tenant identified by the given tenantId.
     * If the tenant is in a "CANCELADO" status, the operation is not allowed and a {@code BusinessException} is thrown.
     * Logs audit events for both successful and failed attempts to update the tenant status.
     *
     * @param tenantId The unique identifier of the tenant whose status is being updated.
     * @param status The new status to be set for the tenant. It should match the {@code EnumTenantStatus} values.
     * @throws ResponseStatusException if the tenant is not found in the repository.
     * @throws BusinessException if an attempt is made to update the status of a tenant in a "CANCELADO" state.
     */
    public void updateTenantStatusById(Long tenantId, String status) {
        logger.debug("REST request to update the status of the given tenant : {}", tenantId);
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));

        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();
        UUID correlationId = getCorrelationIdFromRequest(logger);

        if(Objects.equals(tenant.getStatus(), EnumTenantStatus.CANCELADO)){
            auditService.logAuditEvent(Constants.TENANT_CANCEL, Constants.TENANT, null, Constants.ERROR, "{Erro: Não é possível atualizar um Tenant Cancelado!}",correlationId);
            throw new BusinessException(ENTITY_NAME + " : Não é possível atualizar um Tenant Cancelado",BAD_REQUEST);
        }else{
            tenant.setStatus(EnumTenantStatus.valueOf(status));
            tenant.setUpdateDate(Instant.now());
            tenant.setLastUpdatedBy(currentUser.email());
            tenantRepository.save(tenant);

            auditService.logAuditEvent(Constants.TENANT_CANCEL, Constants.TENANT, null, Constants.SUCCESS, "{}",correlationId);
        }
    }

    /**
     * Ativação manual de um tenant pelo owner do sistema (sem passar pelo pagamento). Só vale para
     * PENDENTE: os demais status têm fluxo próprio (trial, billing, suspensão, cancelamento).
     *
     * @throws ResponseStatusException se o tenant não existe.
     * @throws BusinessException se o tenant não está PENDENTE.
     */
    public void ativarTenant(Long tenantId) {
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResponseStatusException(NOT_FOUND, ENTITY_NAME + " : " + Constants.TENANT_NOT_FOUND));

        CurrentUser currentUser = SecurityUtils.getCurrentUserInfo();
        UUID correlationId = getCorrelationIdFromRequest(logger);
        String detalhe = "{\"tenantId\":" + tenantId + "}";

        if (!Objects.equals(tenant.getStatus(), EnumTenantStatus.PENDENTE)) {
            auditService.logAuditEvent(Constants.TENANT_ACTIVATE, Constants.TENANT, null, Constants.ERROR, detalhe, correlationId);
            throw new BusinessException(Constants.TENANT_ATIVACAO_APENAS_PENDENTE, BAD_REQUEST);
        }

        tenant.setStatus(EnumTenantStatus.ATIVO);
        tenant.setUpdateDate(Instant.now());
        tenant.setLastUpdatedBy(currentUser.email());
        tenantRepository.save(tenant);

        auditService.logAuditEvent(Constants.TENANT_ACTIVATE, Constants.TENANT, null, Constants.SUCCESS, detalhe, correlationId);
    }
}
