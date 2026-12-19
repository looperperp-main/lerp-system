package com.l.erp.cadastroservice.services;

import com.l.erp.cadastroservice.api.dto.ProdutoDTO;
import com.l.erp.cadastroservice.api.dto.ProdutoEstoqueConfigDTO;
import com.l.erp.cadastroservice.api.dto.ProdutoPrecoDTO;
import com.l.erp.cadastroservice.api.mappers.ProdutoMapper;
import com.l.erp.cadastroservice.domain.Pessoa;
import com.l.erp.cadastroservice.domain.Produto;
import com.l.erp.cadastroservice.domain.enumerators.CodigoRegimeTributario;
import com.l.erp.cadastroservice.domain.enumerators.FinalidadeProduto;
import com.l.erp.cadastroservice.domain.enumerators.TipoProduto;
import com.l.erp.cadastroservice.domain.ProdutoEstoqueConfig;
import com.l.erp.cadastroservice.domain.ProdutoFornecedor;
import com.l.erp.cadastroservice.domain.ProdutoPreco;
import com.l.erp.cadastroservice.repository.DepositoRepository;
import com.l.erp.cadastroservice.repository.EstabelecimentoRepository;
import com.l.erp.cadastroservice.repository.FornecedorRepository;
import com.l.erp.cadastroservice.repository.ProdutoCategoriaRepository;
import com.l.erp.cadastroservice.repository.ProdutoRepository;
import com.l.erp.cadastroservice.repository.TabelaPrecoRepository;
import com.l.erp.common.util.Constants;
import com.l.erp.common.api.dto.AuditEventDTO;
import com.l.erp.common.exception.custom.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

import static com.l.erp.cadastroservice.util.SecurityUtils.getCorrelationIdFromRequest;

@Service
public class ProdutoService {

    private final Logger logger = LoggerFactory.getLogger(ProdutoService.class);

    private final ProdutoRepository produtoRepository;
    private final ProdutoCategoriaRepository categoriaRepository;
    private final FornecedorRepository fornecedorRepository;
    private final TabelaPrecoRepository tabelaPrecoRepository;
    private final ProdutoMapper mapper;
    private final DepositoRepository depositoRepository;
    private final AuditProducerService auditProducer;
    private final EstabelecimentoRepository estabelecimentoRepository;

    public ProdutoService(ProdutoRepository produtoRepository,
                          ProdutoCategoriaRepository categoriaRepository,
                          FornecedorRepository fornecedorRepository,
                          TabelaPrecoRepository tabelaPrecoRepository,
                          ProdutoMapper mapper, DepositoRepository depositoRepository, AuditProducerService auditProducer,
                          EstabelecimentoRepository estabelecimentoRepository) {
        this.estabelecimentoRepository = estabelecimentoRepository;
        this.produtoRepository = produtoRepository;
        this.categoriaRepository = categoriaRepository;
        this.fornecedorRepository = fornecedorRepository;
        this.tabelaPrecoRepository = tabelaPrecoRepository;
        this.mapper = mapper;
        this.depositoRepository = depositoRepository;
        this.auditProducer = auditProducer;
    }

    @Transactional(readOnly = true)
    public Page<Produto> findAll(Long tenantId, Pageable pageable) {
        return produtoRepository.findAllByTenantId(tenantId, pageable);
    }

    @Transactional(readOnly = true)
    public Produto findById(UUID id, Long tenantId) {
        return produtoRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> new BusinessException(Constants.PRODUTO_NOT_FOUND, HttpStatus.NOT_FOUND));
    }

    /**
     * Creates a new Produto entity for the specified tenant and user, using the provided DTO data.
     * This method handles the mapping of the DTO to an entity, validation, and persistence.
     * Collections and relationships are processed and saved in a safe transactional manner.
     *
     * @param tenantId the identifier of the tenant creating the Produto
     * @param userId the identifier of the user performing the creation
     * @param dto the ProdutoDTO containing the data to create the Produto entity
     * @return the created and persisted Produto entity
     */
    @Transactional
    public Produto create(Long tenantId, UUID userId, ProdutoDTO dto) {
        UUID correlationID = getCorrelationIdFromRequest(logger);
        Produto produto = mapper.toEntity(dto);
        validarTipo(produto, tenantId);
        produto.setTenantId(tenantId);
        produto.setCreatedAt(Instant.now());
        produto.setCreatedBy(userId);

        if (dto.categoriaId() != null) {
            produto.setCategoria(categoriaRepository.findByIdAndTenantId(dto.categoriaId(), tenantId).orElse(null));
        }

        // No Hibernate, antes de popularmos coleções filhas em Cascade onde o pai tem UUID manual (ou Identity),
        // costuma ser seguro salvar o Pai primeiro, garantindo a existência dele, e depois vincular as filhas.
        Produto savedProduto = produtoRepository.save(produto);

        processarSubEntidades(savedProduto, dto, tenantId, userId, true);

        // Depois de adicionar às coleções, a gente dá um save() final no agregado.
        Produto finalSaved = produtoRepository.save(savedProduto);

        sendAuditEvent(Constants.PRODUTO_CREATION, userId, finalSaved.getId(), Constants.SUCCESS, null, correlationID);
        return finalSaved;
    }

    @Transactional
    public Produto update(UUID id, UUID userId, ProdutoDTO dto, Long tenantId) {
        UUID correlationID = getCorrelationIdFromRequest(logger);
        Produto produto = produtoRepository.findByIdAndTenantId(id, tenantId).orElseThrow(() -> new BusinessException(Constants.PRODUTO_NOT_FOUND, HttpStatus.NOT_FOUND));

        mapper.updateEntityFromDto(dto, produto);
        validarTipo(produto, tenantId);

        produto.setUpdatedAt(Instant.now());
        produto.setLastUpdatedBy(userId);

        if (dto.categoriaId() != null) {
            produto.setCategoria(categoriaRepository.findByIdAndTenantId(dto.categoriaId(), tenantId).orElse(null));
        } else {
            produto.setCategoria(null);
        }

        // Limpa as listas atuais e engatilha a deleção no banco IMEDIATAMENTE
        if(produto.getProdutoPrecos() != null) produto.getProdutoPrecos().clear();
        if(produto.getProdutoFornecedors() != null) produto.getProdutoFornecedors().clear();
        if(produto.getProdutoEstoqueConfigs() != null) produto.getProdutoEstoqueConfigs().clear();

        produtoRepository.saveAndFlush(produto);

        processarSubEntidades(produto, dto, tenantId, userId, false);

        Produto saved = produtoRepository.save(produto);
        sendAuditEvent(Constants.PRODUTO_UPDATE, userId, saved.getId(), Constants.SUCCESS, null, correlationID);
        return saved;
    }

    @Transactional
    public void updateStatus(UUID id, Long tenantId, UUID userId) {
        UUID correlationId = getCorrelationIdFromRequest(logger);
        logger.info("Atualizando status do Produto ID: {}", id);
        Produto produto = produtoRepository.findByIdAndTenantId(id, tenantId)
                .orElseThrow(() -> {
                    sendAuditEvent(Constants.PRODUTO_UPDATE, userId, id, Constants.ERROR, "{Error: Produto não encontrado}", correlationId);
                    return new BusinessException(Constants.PRODUTO_NOT_FOUND, HttpStatus.NOT_FOUND);
                });
        produto.setAtivo(!produto.getAtivo());
        produto.setLastUpdatedBy(userId);
        produto.setUpdatedAt(Instant.now());
        produtoRepository.save(produto);
        sendAuditEvent(Constants.PRODUTO_UPDATE, userId, id, Constants.SUCCESS, "{Status Alterado: " + produto.getAtivo() + "}", correlationId);
    }

    /**
     * Regime do emitente = CRT do estabelecimento PRÓPRIO do tenant (o mesmo que o emissor usa em
     * {@code EmissaoPartesInternoController}). Um tenant pode ter várias filiais, mas só uma é
     * {@code proprio=true} (índice único parcial), então a regra é determinística: filiais com CRT
     * diferente do próprio não influenciam o cadastro de produto. Sem estabelecimento próprio
     * (tenant ainda em onboarding) cai no regime normal, o mais exigente.
     */
    private boolean emitenteSimples(Long tenantId) {
        return estabelecimentoRepository.findByTenantIdAndProprioTrue(tenantId)
                .map(e -> e.getCrt() == CodigoRegimeTributario.SIMPLES_NACIONAL)
                .orElse(false);
    }

    // Nulo = MERCADORIA (compatibilidade com clientes que ainda não enviam o campo).
    private void validarTipo(Produto produto, Long tenantId) {
        if (produto.getTipo() == null) {
            produto.setTipo(TipoProduto.MERCADORIA);
        }
        // D6 (spec/modulos/estoque/estoque.md §12) — nulo = REVENDA (compatibilidade com
        // clientes que ainda não enviam o campo; produtos existentes são todos de revenda).
        if (produto.getFinalidade() == null) {
            produto.setFinalidade(FinalidadeProduto.REVENDA);
        }
        boolean temCodigoServico = produto.getCodigoServico() != null && !produto.getCodigoServico().isBlank();
        // Simples Nacional (só mercadoria): ICMS vai por CSOSN e a NF-e não leva IBS/CBS, então
        // classTrib/cstIbsCbs deixam de ser obrigatórios e o CSOSN passa a ser. Serviço (NFS-e) não muda.
        boolean simples = false;
        if (produto.getTipo() == TipoProduto.MERCADORIA) {
            if (produto.getNcm() == null || produto.getNcm().isBlank()) {
                throw new BusinessException(Constants.PRODUTO_NCM_OBRIGATORIO_MERCADORIA, HttpStatus.BAD_REQUEST);
            }
            if (temCodigoServico) {
                throw new BusinessException(Constants.PRODUTO_CODIGO_SERVICO_APENAS_SERVICO, HttpStatus.BAD_REQUEST);
            }
            if (produto.getOrigem() == null || !produto.getOrigem().matches("[0-8]")) {
                throw new BusinessException(Constants.PRODUTO_ORIGEM_OBRIGATORIA_MERCADORIA, HttpStatus.BAD_REQUEST);
            }
            simples = emitenteSimples(tenantId);
            if (simples) {
                if (produto.getCsosn() == null || !produto.getCsosn().matches("\\d{3}")) {
                    throw new BusinessException(Constants.PRODUTO_CSOSN_OBRIGATORIO_SIMPLES, HttpStatus.BAD_REQUEST);
                }
            } else if (produto.getClassTrib() == null || produto.getClassTrib().isBlank()) {
                throw new BusinessException(Constants.PRODUTO_CLASS_TRIB_OBRIGATORIO_MERCADORIA, HttpStatus.BAD_REQUEST);
            }
        } else if (!temCodigoServico) {
            throw new BusinessException(Constants.PRODUTO_CODIGO_SERVICO_OBRIGATORIO, HttpStatus.BAD_REQUEST);
        } else if (produto.getClassTrib() == null || produto.getClassTrib().isBlank()) {
            throw new BusinessException(Constants.PRODUTO_CLASS_TRIB_OBRIGATORIO_SERVICO, HttpStatus.BAD_REQUEST);
        } else if (produto.getCodigoTributacaoNacional() == null
                || !produto.getCodigoTributacaoNacional().matches("\\d{6}")) {
            throw new BusinessException(Constants.PRODUTO_CODIGO_TRIBUTACAO_NACIONAL_INVALIDO, HttpStatus.BAD_REQUEST);
        }
        // CST do IBS/CBS vale para os dois tipos (NF-e de mercadoria e documento de serviço).
        // No Simples o CST é opcional, mas se vier tem que ter 3 dígitos.
        boolean cstInformado = produto.getCstIbsCbs() != null && !produto.getCstIbsCbs().isBlank();
        if (cstInformado ? !produto.getCstIbsCbs().matches("\\d{3}") : !simples) {
            throw new BusinessException(Constants.PRODUTO_CST_IBS_CBS_OBRIGATORIO, HttpStatus.BAD_REQUEST);
        }
        // NBS é opcional (cNBS minOccurs=0 no XSD do ADN); se vier tem que ter 9 dígitos.
        if (produto.getNbs() != null && !produto.getNbs().isBlank() && !produto.getNbs().matches("\\d{9}")) {
            throw new BusinessException(Constants.PRODUTO_NBS_INVALIDO, HttpStatus.BAD_REQUEST);
        }
        // CSOSN é obrigatório só para mercadoria do Simples (acima); nos demais casos é opcional,
        // mas se vier tem que ter 3 dígitos.
        if (produto.getCsosn() != null && !produto.getCsosn().isBlank() && !produto.getCsosn().matches("\\d{3}")) {
            throw new BusinessException(Constants.PRODUTO_CSOSN_INVALIDO, HttpStatus.BAD_REQUEST);
        }
    }

    private void processarSubEntidades(Produto produto, ProdutoDTO dto, Long tenantId, UUID userId, boolean isCreate) {
        processProducts(produto, dto, tenantId, userId, isCreate);

        processSuppliers(produto, dto, tenantId, userId, isCreate);

        processEstoque(produto, dto, tenantId, userId, isCreate);
    }

    private void processEstoque(Produto produto, ProdutoDTO dto, Long tenantId, UUID userId, boolean isCreate) {
        if (dto.estoqueConfigs() != null) {
            produto.getProdutoEstoqueConfigs().addAll(dto.estoqueConfigs().stream().map(configDto -> {
                ProdutoEstoqueConfig config = new ProdutoEstoqueConfig();
                config.setTenantId(tenantId);
                config.setProduto(produto);
                // VINCULA O DEPÓSITO (Obrigatório)
                vinculaDeposito(tenantId, configDto, config);
                // Precedência: fornecedorPreferencial explícito no config > flag preferencial no ProdutoFornecedor
                if (configDto.fornecedorPreferencialId() != null) {
                    config.setFornecedorPreferencial(produto.getProdutoFornecedors().stream()
                            .filter(f -> f.getFornecedor() != null && f.getFornecedor().getId().equals(configDto.fornecedorPreferencialId()))
                            .findFirst().orElse(null));
                } else {
                    config.setFornecedorPreferencial(produto.getProdutoFornecedors().stream()
                            .filter(f -> Boolean.TRUE.equals(f.getPreferencial()))
                            .findFirst().orElse(null));
                }
                config.setEstoqueMinimo(configDto.estoqueMinimo());
                config.setEstoqueMaximo(configDto.estoqueMaximo());
                config.setPontoReposicao(configDto.pontoReposicao());
                config.setLeadTimeDias(configDto.leadTimeDias());
                if(isCreate){
                    config.setCreatedAt(Instant.now());
                    config.setCreatedBy(userId);
                }else{
                    // Front não envia createdAt/createdBy nas linhas de estoqueConfig — sem
                    // fallback, todo update com estoqueConfigs quebrava com ConstraintViolationException (NotNull).
                    config.setCreatedAt(configDto.createdAt() != null ? configDto.createdAt() : Instant.now());
                    config.setCreatedBy(configDto.createdBy() != null ? configDto.createdBy() : userId);
                    config.setUpdatedAt(Instant.now());
                    config.setLastUpdatedBy(userId);
                }
                return config;
            }).collect(Collectors.toSet()));
        }
    }

    private void vinculaDeposito(Long tenantId, ProdutoEstoqueConfigDTO configDto, ProdutoEstoqueConfig config) {
        if(configDto.depositoId() != null) {
            config.setDeposito(depositoRepository.findByTenantIdAndId(tenantId, configDto.depositoId()).orElseThrow(() -> new BusinessException("Depósito não encontrado", HttpStatus.BAD_REQUEST)));
        } else {
            throw new BusinessException("Depósito é obrigatório na configuração de estoque", HttpStatus.BAD_REQUEST);
        }
    }

    private void processSuppliers(Produto produto, ProdutoDTO dto, Long tenantId, UUID userId, boolean isCreate) {
        if (dto.fornecedores() != null) {
            produto.getProdutoFornecedors().addAll(dto.fornecedores().stream().map(fornDto -> {
                ProdutoFornecedor fornecedor = new ProdutoFornecedor();
                fornecedor.setTenantId(tenantId);
                fornecedor.setProduto(produto);
                fornecedor.setFornecedor(fornecedorRepository.findByIdAndTenantId(fornDto.fornecedorId(), tenantId)
                        .orElseThrow(() -> new BusinessException(Constants.FORNECEDORES_NOT_FOUND, HttpStatus.BAD_REQUEST)));
                fornecedor.setCodigoProdutoFornecedor(fornDto.codigoProdutoFornecedor());
                fornecedor.setPrecoCusto(fornDto.precoCusto());
                fornecedor.setLeadTimeDias(fornDto.leadTimeDias());
                fornecedor.setPreferencial(fornDto.preferencial());
                fornecedor.setAtivo(fornDto.ativo());
                // Front não envia createdAt/createdBy nas linhas de fornecedor — sem fallback,
                // todo update com fornecedores quebrava com ConstraintViolationException (NotNull).
                fornecedor.setCreatedAt(isCreate || fornDto.createdAt() == null ? Instant.now() : fornDto.createdAt());
                fornecedor.setCreatedBy(isCreate || fornDto.createdBy() == null ? userId : fornDto.createdBy());
                if (!isCreate) {
                    fornecedor.setUpdatedAt(Instant.now());
                    fornecedor.setLastUpdatedBy(userId);
                }
                return fornecedor;
            }).collect(Collectors.toSet()));
        }
    }

    private void processProducts(Produto produto, ProdutoDTO dto, Long tenantId, UUID userId, boolean isCreate) {
        if (dto.precos() != null) {
            validarVigenciaPrecos(dto.precos());
            produto.getProdutoPrecos().addAll(dto.precos().stream().map(precoDto -> {
                ProdutoPreco preco = new ProdutoPreco();
                preco.setTenantId(tenantId);
                preco.setProduto(produto);
                preco.setTabelaPreco(tabelaPrecoRepository.findByIdAndTenantId(precoDto.tabelaPrecoId(), tenantId)
                        .orElseThrow(() -> new BusinessException(Constants.TABELA_PRECO_NOT_FOUND, HttpStatus.BAD_REQUEST)));
                preco.setPreco(precoDto.preco());
                preco.setInicioVigencia(precoDto.inicioVigencia());
                preco.setFimVigencia(precoDto.fimVigencia());
                // Front não envia createdAt/createdBy nas linhas de preço — sem fallback, todo
                // update com precos quebrava com ConstraintViolationException (NotNull).
                preco.setCreatedAt(isCreate || precoDto.createdAt() == null ? Instant.now() : precoDto.createdAt());
                preco.setCreatedBy(isCreate || precoDto.createdBy() == null ? userId : precoDto.createdBy());
                if (!isCreate) {
                    preco.setUpdatedAt(Instant.now());
                    preco.setLastUpdatedBy(userId);
                }
                return preco;
            }).collect(Collectors.toSet()));
        }
    }

    private void validarVigenciaPrecos(List<ProdutoPrecoDTO> precos) {
        for (ProdutoPrecoDTO p : precos) {
            if (p.fimVigencia() != null && p.inicioVigencia().isAfter(p.fimVigencia())) {
                throw new BusinessException(Constants.PRODUTO_PRECO_VIGENCIA_INVALIDA, HttpStatus.BAD_REQUEST);
            }
        }
        for (List<ProdutoPrecoDTO> porTabela : precos.stream().collect(Collectors.groupingBy(ProdutoPrecoDTO::tabelaPrecoId)).values()) {
            for (int i = 0; i < porTabela.size(); i++) {
                for (int j = i + 1; j < porTabela.size(); j++) {
                    if (seSobrepoe(porTabela.get(i), porTabela.get(j))) {
                        throw new BusinessException(Constants.PRODUTO_PRECO_VIGENCIA_SOBREPOSTA, HttpStatus.BAD_REQUEST);
                    }
                }
            }
        }
    }

    private boolean seSobrepoe(ProdutoPrecoDTO a, ProdutoPrecoDTO b) {
        LocalDate fimA = a.fimVigencia() != null ? a.fimVigencia() : LocalDate.MAX;
        LocalDate fimB = b.fimVigencia() != null ? b.fimVigencia() : LocalDate.MAX;
        return !a.inicioVigencia().isAfter(fimB) && !b.inicioVigencia().isAfter(fimA);
    }

    private void sendAuditEvent(String action, UUID actorId, UUID targetId, String result, String detailsJson, UUID correlationId) {
        AuditEventDTO auditEvent = new AuditEventDTO(
                action, actorId, Constants.PRODUTO, targetId, result, detailsJson, correlationId, Instant.now()
        );
        auditProducer.sendAuditEvent(auditEvent);
    }


}
