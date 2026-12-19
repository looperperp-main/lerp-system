package com.l.erp.cadastroservice;

import com.l.erp.cadastroservice.api.dto.ProdutoDTO;
import com.l.erp.cadastroservice.api.dto.ProdutoEstoqueConfigDTO;
import com.l.erp.cadastroservice.api.dto.ProdutoPrecoDTO;
import com.l.erp.cadastroservice.api.mappers.ProdutoMapper;
import com.l.erp.cadastroservice.domain.Estabelecimento;
import com.l.erp.cadastroservice.domain.Produto;
import com.l.erp.cadastroservice.domain.ProdutoCategoria;
import com.l.erp.cadastroservice.domain.ProdutoPreco;
import com.l.erp.cadastroservice.domain.TabelaPreco;
import com.l.erp.cadastroservice.domain.enumerators.CodigoRegimeTributario;
import com.l.erp.cadastroservice.domain.enumerators.FinalidadeProduto;
import com.l.erp.cadastroservice.domain.enumerators.TipoProduto;
import com.l.erp.cadastroservice.repository.DepositoRepository;
import com.l.erp.cadastroservice.repository.EstabelecimentoRepository;
import com.l.erp.cadastroservice.repository.FornecedorRepository;
import com.l.erp.cadastroservice.repository.ProdutoCategoriaRepository;
import com.l.erp.cadastroservice.repository.ProdutoRepository;
import com.l.erp.cadastroservice.repository.TabelaPrecoRepository;
import com.l.erp.cadastroservice.services.AuditProducerService;
import com.l.erp.cadastroservice.services.ProdutoService;
import com.l.erp.common.exception.custom.BusinessException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProdutoServiceTest {

    @Mock private ProdutoRepository produtoRepository;
    @Mock private ProdutoCategoriaRepository categoriaRepository;
    @Mock private FornecedorRepository fornecedorRepository;
    @Mock private TabelaPrecoRepository tabelaPrecoRepository;
    @Mock private ProdutoMapper mapper;
    @Mock private DepositoRepository depositoRepository;
    @Mock private AuditProducerService auditProducer;
    // Sem stub, o Mockito devolve Optional.empty => emitente sem estabelecimento próprio => regime normal.
    @Mock private EstabelecimentoRepository estabelecimentoRepository;

    @InjectMocks private ProdutoService produtoService;

    private void emitenteComCrt(CodigoRegimeTributario crt) {
        Estabelecimento proprio = new Estabelecimento();
        proprio.setCrt(crt);
        when(estabelecimentoRepository.findByTenantIdAndProprioTrue(TENANT_ID)).thenReturn(Optional.of(proprio));
    }

    private static Produto mercadoriaSimples(String csosn) {
        Produto produto = new Produto();
        produto.setTipo(TipoProduto.MERCADORIA);
        produto.setNcm("84716052");
        produto.setOrigem("0");
        produto.setCsosn(csosn);
        return produto;
    }

    @Test
    void create_simplesMercadoriaSemCsosn_lancaBadRequest() {
        emitenteComCrt(CodigoRegimeTributario.SIMPLES_NACIONAL);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mercadoriaSimples(null));

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CSOSN")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_simplesMercadoriaComCsosnSemClassTribNemCst_salva() {
        emitenteComCrt(CodigoRegimeTributario.SIMPLES_NACIONAL);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mercadoriaSimples("102"));
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(null, null));

        assertThat(saved.getCsosn()).isEqualTo("102");
    }

    @Test
    void create_simplesMercadoriaSemOrigem_continuaExigindoOrigem() {
        Produto mapped = mercadoriaSimples("102");
        mapped.setOrigem(null);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Origem");
    }

    @Test
    void create_simplesCstInformadoMalFormado_lancaBadRequest() {
        emitenteComCrt(CodigoRegimeTributario.SIMPLES_NACIONAL);
        Produto mapped = mercadoriaSimples("102");
        mapped.setCstIbsCbs("12");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CST do IBS/CBS");
    }

    @Test
    void create_regimeNormalSemClassTrib_continuaExigindo() {
        emitenteComCrt(CodigoRegimeTributario.REGIME_NORMAL);
        Produto mapped = mercadoriaCompleta();
        mapped.setClassTrib(null);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cClassTrib");
    }

    private static final Long TENANT_ID = 1L;
    private static final UUID USER_ID = UUID.randomUUID();

    private ProdutoDTO dto(UUID categoriaId, List<ProdutoEstoqueConfigDTO> estoqueConfigs) {
        return new ProdutoDTO(null, TENANT_ID, categoriaId, "SKU1", null, "Produto 1", null,
                TipoProduto.MERCADORIA, FinalidadeProduto.REVENDA, "UN",
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, true,
                null, null, null, null, null, null, estoqueConfigs);
    }

    @Test
    void findById_crossTenant_lanca404() {
        UUID id = UUID.randomUUID();
        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> produtoService.findById(id, TENANT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void findById_mesmoTenant_usaQueryComEscopoDeTenant() {
        UUID id = UUID.randomUUID();
        Produto produto = new Produto();
        produto.setId(id);
        produto.setTenantId(TENANT_ID);
        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.of(produto));

        assertThat(produtoService.findById(id, TENANT_ID).getId()).isEqualTo(id);
        verify(produtoRepository).findByIdAndTenantId(id, TENANT_ID);
    }

    @Test
    void create_semCategoria_naoConsultaCategoriaRepository() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(null, null));

        assertThat(saved.getTenantId()).isEqualTo(TENANT_ID);
        assertThat(saved.getCategoria()).isNull();
        verify(categoriaRepository, never()).findByIdAndTenantId(any(), any());
    }

    @Test
    void create_comCategoriaValida_vinculaCategoria() {
        UUID categoriaId = UUID.randomUUID();
        ProdutoCategoria categoria = ProdutoCategoria.builder().id(categoriaId).build();
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");

        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);
        when(categoriaRepository.findByIdAndTenantId(categoriaId, TENANT_ID)).thenReturn(Optional.of(categoria));
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(categoriaId, null));

        assertThat(saved.getCategoria()).isEqualTo(categoria);
        verify(produtoRepository, times(2)).save(any(Produto.class));
    }

    @Test
    void create_estoqueConfigSemDeposito_lancaBadRequest() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");
        ProdutoEstoqueConfigDTO configSemDeposito = new ProdutoEstoqueConfigDTO(
                null, TENANT_ID, null, null, null, null, null, null, null, null, null, null);

        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, List.of(configSemDeposito))))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("obrigatório")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_tipoNulo_defaultParaMercadoria() {
        Produto mapped = new Produto();
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(null, null));

        assertThat(saved.getTipo()).isEqualTo(TipoProduto.MERCADORIA);
    }

    @Test
    void create_finalidadeNula_defaultParaRevenda() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(null, null));

        assertThat(saved.getFinalidade()).isEqualTo(FinalidadeProduto.REVENDA);
    }

    @Test
    void create_mercadoriaSemNcm_lancaBadRequest() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("NCM")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_servicoSemCodigoServico_lancaBadRequest() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.SERVICO);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Código de serviço")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_servicoComCodigoServicoSemClassTrib_lancaBadRequest() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.SERVICO);
        mapped.setCodigoServico("SRV01");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cClassTrib")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_servicoSemCodigoTributacaoNacional_lancaBadRequest() {
        Produto mapped = servicoCompleto();
        mapped.setCodigoTributacaoNacional(null);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cTribNac")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_servicoComCodigoTributacaoNacionalSemSeisDigitos_lancaBadRequest() {
        Produto mapped = servicoCompleto();
        mapped.setCodigoTributacaoNacional("0101");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("6 dígitos");
    }

    @Test
    void create_servicoCompletoComCodigoTributacaoNacional_salva() {
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(servicoCompleto());
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto saved = produtoService.create(TENANT_ID, USER_ID, dto(null, null));

        assertThat(saved.getCodigoTributacaoNacional()).isEqualTo("010101");
    }

    @Test
    void create_servicoComNbsInvalido_lancaBadRequest() {
        Produto mapped = servicoCompleto();
        mapped.setNbs("1150110");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("NBS");
    }

    @Test
    void create_servicoComNbsValidoOuVazio_salva() {
        Produto comNbs = servicoCompleto();
        comNbs.setNbs("115011000");
        Produto semNbs = servicoCompleto();
        semNbs.setNbs("");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(comNbs, semNbs);
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(produtoService.create(TENANT_ID, USER_ID, dto(null, null)).getNbs()).isEqualTo("115011000");
        assertThat(produtoService.create(TENANT_ID, USER_ID, dto(null, null)).getNbs()).isEmpty();
    }

    private static Produto servicoCompleto() {
        Produto produto = new Produto();
        produto.setTipo(TipoProduto.SERVICO);
        produto.setCodigoServico("01.01");
        produto.setClassTrib("000001");
        produto.setCstIbsCbs("000");
        produto.setCodigoTributacaoNacional("010101");
        return produto;
    }

    private static Produto mercadoriaCompleta() {
        Produto produto = new Produto();
        produto.setTipo(TipoProduto.MERCADORIA);
        produto.setNcm("84716052");
        produto.setOrigem("0");
        produto.setClassTrib("000001");
        produto.setCstIbsCbs("000");
        return produto;
    }

    @Test
    void create_mercadoriaSemOrigem_lancaBadRequest() {
        Produto mapped = mercadoriaCompleta();
        mapped.setOrigem("");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Origem")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void create_mercadoriaComOrigemForaDeZeroAOito_lancaBadRequest() {
        Produto mapped = mercadoriaCompleta();
        mapped.setOrigem("9");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Origem");
    }

    @Test
    void create_mercadoriaSemClassTrib_lancaBadRequest() {
        Produto mapped = mercadoriaCompleta();
        mapped.setClassTrib(null);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cClassTrib");
    }

    @Test
    void create_mercadoriaSemCstIbsCbs_lancaBadRequest() {
        Produto mapped = mercadoriaCompleta();
        mapped.setCstIbsCbs("");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CST do IBS/CBS");
    }

    @Test
    void create_servicoSemCstIbsCbs_lancaBadRequest() {
        Produto mapped = servicoCompleto();
        mapped.setCstIbsCbs(null);
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("CST do IBS/CBS");
    }

    @Test
    void create_mercadoriaComCodigoServico_lancaBadRequest() {
        Produto mapped = new Produto();
        mapped.setTipo(TipoProduto.MERCADORIA);
        mapped.setNcm("12345678");
        mapped.setOrigem("0");
        mapped.setClassTrib("000001");
        mapped.setCstIbsCbs("000");
        mapped.setCodigoServico("SRV01");
        when(mapper.toEntity(any(ProdutoDTO.class))).thenReturn(mapped);

        assertThatThrownBy(() -> produtoService.create(TENANT_ID, USER_ID, dto(null, null)))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("Código de serviço")
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    @Test
    void update_naoEncontrado_lanca404() {
        UUID id = UUID.randomUUID();
        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> produtoService.update(id, USER_ID, dto(null, null), TENANT_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void update_semCategoriaId_removeCategoriaExistente() {
        UUID id = UUID.randomUUID();
        Produto existing = new Produto();
        existing.setId(id);
        existing.setTipo(TipoProduto.MERCADORIA);
        existing.setNcm("12345678");
        existing.setOrigem("0");
        existing.setClassTrib("000001");
        existing.setCstIbsCbs("000");
        existing.setCategoria(ProdutoCategoria.builder().id(UUID.randomUUID()).build());

        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.of(existing));
        when(produtoRepository.saveAndFlush(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));

        Produto updated = produtoService.update(id, USER_ID, dto(null, null), TENANT_ID);

        assertThat(updated.getCategoria()).isNull();
    }

    @Test
    void update_precoSemCreatedAtCreatedBy_naoLancaExcecao() {
        // Regressão: o front nunca envia createdAt/createdBy nas linhas de preço/fornecedor/
        // estoqueConfig (o formulário Angular não tem esses campos), então esses valores chegam
        // sempre nulos no update — sem fallback, isso violava o @NotNull da entidade.
        UUID id = UUID.randomUUID();
        Produto existing = new Produto();
        existing.setId(id);
        existing.setTipo(TipoProduto.MERCADORIA);
        existing.setNcm("12345678");
        existing.setOrigem("0");
        existing.setClassTrib("000001");
        existing.setCstIbsCbs("000");

        ProdutoPrecoDTO precoSemAuditoria = new ProdutoPrecoDTO(
                null, TENANT_ID, UUID.randomUUID(), BigDecimal.TEN, LocalDate.now(), null,
                null, null, null, null);
        ProdutoDTO dtoComPreco = new ProdutoDTO(null, TENANT_ID, null, "SKU1", null, "Produto 1", null,
                TipoProduto.MERCADORIA, FinalidadeProduto.REVENDA, "UN",
                null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null, true,
                null, null, null, null, List.of(precoSemAuditoria), null, null);

        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.of(existing));
        when(produtoRepository.saveAndFlush(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(produtoRepository.save(any(Produto.class))).thenAnswer(inv -> inv.getArgument(0));
        when(tabelaPrecoRepository.findByIdAndTenantId(any(UUID.class), any(Long.class)))
                .thenReturn(Optional.of(TabelaPreco.builder().id(UUID.randomUUID()).build()));

        Produto updated = produtoService.update(id, USER_ID, dtoComPreco, TENANT_ID);

        ProdutoPreco preco = updated.getProdutoPrecos().iterator().next();
        assertThat(preco.getCreatedAt()).isNotNull();
        assertThat(preco.getCreatedBy()).isEqualTo(USER_ID);
    }

    @Test
    void updateStatus_naoEncontrado_lanca404() {
        UUID id = UUID.randomUUID();
        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> produtoService.updateStatus(id, TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class)
                .extracting(e -> ((BusinessException) e).getStatus())
                .isEqualTo(HttpStatus.NOT_FOUND);
    }

    @Test
    void updateStatus_alternaAtivo() {
        UUID id = UUID.randomUUID();
        Produto produto = new Produto();
        produto.setId(id);
        produto.setAtivo(true);

        when(produtoRepository.findByIdAndTenantId(id, TENANT_ID)).thenReturn(Optional.of(produto));

        produtoService.updateStatus(id, TENANT_ID, USER_ID);

        assertThat(produto.getAtivo()).isFalse();
        verify(produtoRepository).save(produto);
    }
}
