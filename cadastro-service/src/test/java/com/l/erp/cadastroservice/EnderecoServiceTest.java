package com.l.erp.cadastroservice;

import com.l.erp.cadastroservice.api.dto.EnderecoRequestDTO;
import com.l.erp.cadastroservice.domain.Endereco;
import com.l.erp.cadastroservice.domain.Estabelecimento;
import com.l.erp.cadastroservice.domain.Pessoa;
import com.l.erp.cadastroservice.domain.enumerators.TipoEndereco;
import com.l.erp.cadastroservice.domain.enumerators.TipoPessoa;
import com.l.erp.cadastroservice.repository.EnderecoRepository;
import com.l.erp.cadastroservice.services.EnderecoService;
import com.l.erp.cadastroservice.services.EstabelecimentoService;
import com.l.erp.cadastroservice.services.PessoaService;
import com.l.erp.cadastroservice.util.Utils;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import org.springframework.http.HttpStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EnderecoServiceTest {

    @Mock
    private EnderecoRepository enderecoRepository;

    @Mock
    private PessoaService pessoaService;

    @Mock
    private EstabelecimentoService estabelecimentoService;

    @Mock
    private Utils utils;

    @InjectMocks
    private EnderecoService enderecoService;

    private static final Long TENANT_ID = 1L;
    private static final UUID USER_ID = UUID.randomUUID();

    private Pessoa buildPessoa(UUID pessoaId) {
        Pessoa pessoa = new Pessoa();
        pessoa.setId(pessoaId);
        pessoa.setTenantId(TENANT_ID);
        pessoa.setTipo(TipoPessoa.PF);
        return pessoa;
    }

    private EnderecoRequestDTO buildDto(TipoEndereco tipo, boolean principal) {
        return new EnderecoRequestDTO(
                tipo, "Rua das Flores", "123", null, "Centro",
                "São Paulo", "SP", "01234-567", "3550308", "Brasil", principal
        );
    }

    private EnderecoRequestDTO buildDtoSemIbge(TipoEndereco tipo, boolean principal) {
        return new EnderecoRequestDTO(
                tipo, "Rua das Flores", "123", null, "Centro",
                "São Paulo", "SP", "01234-567", null, "Brasil", principal
        );
    }

    @Test
    void shouldCreateEnderecoFiscal() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        EnderecoRequestDTO dto = buildDto(TipoEndereco.FISCAL, true);

        Endereco saved = new Endereco();
        saved.setId(UUID.randomUUID());
        saved.setTipo(TipoEndereco.FISCAL);
        saved.setPrincipal(true);
        saved.setPessoa(pessoa);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(enderecoRepository.save(any(Endereco.class))).thenReturn(saved);

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getTipo()).isEqualTo(TipoEndereco.FISCAL);
        assertThat(result.getPrincipal()).isTrue();
        verify(enderecoRepository).save(any(Endereco.class));
    }

    @Test
    void shouldCreateEnderecoEntrega() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        EnderecoRequestDTO dto = buildDto(TipoEndereco.ENTREGA, false);

        Endereco saved = new Endereco();
        saved.setId(UUID.randomUUID());
        saved.setTipo(TipoEndereco.ENTREGA);
        saved.setPrincipal(false);
        saved.setPessoa(pessoa);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(enderecoRepository.save(any(Endereco.class))).thenReturn(saved);

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getTipo()).isEqualTo(TipoEndereco.ENTREGA);
        assertThat(result.getPrincipal()).isFalse();
    }

    @Test
    void shouldCreateEnderecoCobranca() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        EnderecoRequestDTO dto = buildDto(TipoEndereco.COBRANCA, false);

        Endereco saved = new Endereco();
        saved.setId(UUID.randomUUID());
        saved.setTipo(TipoEndereco.COBRANCA);
        saved.setPrincipal(false);
        saved.setPessoa(pessoa);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(enderecoRepository.save(any(Endereco.class))).thenReturn(saved);

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getTipo()).isEqualTo(TipoEndereco.COBRANCA);
    }

    @Test
    void shouldRouteToEstabelecimentoMatrizWhenPessoaIsPJ() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        pessoa.setTipo(TipoPessoa.PJ);
        EnderecoRequestDTO dto = buildDto(TipoEndereco.FISCAL, true);

        Estabelecimento matriz = new Estabelecimento();
        matriz.setId(UUID.randomUUID());

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(estabelecimentoService.buscarMatrizPorPessoa(pessoaId, TENANT_ID)).thenReturn(matriz);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> inv.getArgument(0));

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getEstabelecimento()).isEqualTo(matriz);
        assertThat(result.getPessoa()).isNull();
    }

    /** A filial emite nota com o próprio endereço: com estabelecimentoId o endereço da PJ vai pra ela, não pra matriz. */
    @Test
    void shouldRouteToFilialWhenEstabelecimentoIdInformado() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        pessoa.setTipo(TipoPessoa.PJ);
        EnderecoRequestDTO dto = buildDto(TipoEndereco.FISCAL, true);

        Estabelecimento filial = new Estabelecimento();
        filial.setId(UUID.randomUUID());

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(estabelecimentoService.findById(filial.getId(), pessoaId, TENANT_ID)).thenReturn(filial);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> inv.getArgument(0));

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID, filial.getId());

        assertThat(result.getEstabelecimento()).isSameAs(filial);
        assertThat(result.getPessoa()).isNull();
        verify(estabelecimentoService, never()).buscarMatrizPorPessoa(any(), any());
    }

    /** Filial de outra pessoa/tenant não pode receber endereço: o findById do estabelecimento confere e lança 404. */
    @Test
    void shouldRejectFilialDeOutraPessoa() {
        UUID pessoaId = UUID.randomUUID();
        UUID filialAlheiaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        pessoa.setTipo(TipoPessoa.PJ);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(estabelecimentoService.findById(filialAlheiaId, pessoaId, TENANT_ID))
                .thenThrow(new BusinessException(Constants.ESTABELECIMENTO_NOT_FOUND, HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> enderecoService.create(
                pessoaId, buildDto(TipoEndereco.FISCAL, true), TENANT_ID, USER_ID, filialAlheiaId))
                .isInstanceOf(BusinessException.class);
        verify(enderecoRepository, never()).save(any(Endereco.class));
    }

    /** Pessoa física não tem estabelecimento: informar um é erro de cliente (400), não grava em lugar nenhum. */
    @Test
    void shouldRejectEstabelecimentoIdParaPessoaFisica() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);

        assertThatThrownBy(() -> enderecoService.create(
                pessoaId, buildDto(TipoEndereco.FISCAL, true), TENANT_ID, USER_ID, UUID.randomUUID()))
                .isInstanceOf(BusinessException.class)
                .hasMessage(Constants.END_ESTABELECIMENTO_SO_PESSOA_JURIDICA);
        verify(enderecoRepository, never()).save(any(Endereco.class));
    }

    /** cMun obrigatório no XML da NF-e pro emitente — endereço de Estabelecimento sem ibgeCodigo é 400. */
    @Test
    void shouldRejectEnderecoDeEstabelecimentoSemIbgeCodigo() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        pessoa.setTipo(TipoPessoa.PJ);
        EnderecoRequestDTO dto = buildDtoSemIbge(TipoEndereco.FISCAL, true);

        Estabelecimento matriz = new Estabelecimento();
        matriz.setId(UUID.randomUUID());

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(estabelecimentoService.buscarMatrizPorPessoa(pessoaId, TENANT_ID)).thenReturn(matriz);

        assertThatThrownBy(() -> enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }

    /** Endereço de Pessoa PF direto continua com ibgeCodigo opcional. */
    @Test
    void shouldAllowEnderecoDePessoaFisicaSemIbgeCodigo() {
        UUID pessoaId = UUID.randomUUID();
        Pessoa pessoa = buildPessoa(pessoaId);
        EnderecoRequestDTO dto = buildDtoSemIbge(TipoEndereco.FISCAL, true);

        when(pessoaService.findByIdAndTenant(pessoaId, TENANT_ID)).thenReturn(pessoa);
        when(enderecoRepository.save(any(Endereco.class))).thenAnswer(inv -> inv.getArgument(0));

        Endereco result = enderecoService.create(pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getIbgeCodigo()).isNull();
        assertThat(result.getPessoa()).isEqualTo(pessoa);
    }

    @Test
    void shouldFindAllByPessoa() {
        UUID pessoaId = UUID.randomUUID();
        Endereco e = new Endereco();
        e.setId(UUID.randomUUID());

        when(enderecoRepository.findAllByPessoaIdAndTenantId(pessoaId, TENANT_ID)).thenReturn(List.of(e));

        List<Endereco> result = enderecoService.findAllByPessoa(pessoaId, TENANT_ID);

        assertThat(result).hasSize(1);
    }

    @Test
    void shouldFindEnderecoById() {
        UUID enderecoId = UUID.randomUUID();
        UUID pessoaId = UUID.randomUUID();

        Endereco e = new Endereco();
        e.setId(enderecoId);

        when(enderecoRepository.findByIdAndPessoaIdAndTenantId(enderecoId, pessoaId, TENANT_ID))
                .thenReturn(Optional.of(e));

        Endereco result = enderecoService.findById(enderecoId, pessoaId, TENANT_ID);

        assertThat(result.getId()).isEqualTo(enderecoId);
    }

    @Test
    void shouldThrowWhenEnderecoNotFound() {
        UUID enderecoId = UUID.randomUUID();
        UUID pessoaId = UUID.randomUUID();

        when(enderecoRepository.findByIdAndPessoaIdAndTenantId(enderecoId, pessoaId, TENANT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> enderecoService.findById(enderecoId, pessoaId, TENANT_ID))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void shouldUpdateEnderecoParaFiscal() {
        UUID enderecoId = UUID.randomUUID();
        UUID pessoaId = UUID.randomUUID();

        Endereco existing = new Endereco();
        existing.setId(enderecoId);
        existing.setTipo(TipoEndereco.ENTREGA);

        EnderecoRequestDTO dto = buildDto(TipoEndereco.FISCAL, true);

        Endereco updated = new Endereco();
        updated.setId(enderecoId);
        updated.setTipo(TipoEndereco.FISCAL);
        updated.setPrincipal(true);

        when(enderecoRepository.findByIdAndPessoaIdAndTenantId(enderecoId, pessoaId, TENANT_ID))
                .thenReturn(Optional.of(existing));
        when(enderecoRepository.save(any(Endereco.class))).thenReturn(updated);

        Endereco result = enderecoService.update(enderecoId, pessoaId, dto, TENANT_ID, USER_ID);

        assertThat(result.getTipo()).isEqualTo(TipoEndereco.FISCAL);
        assertThat(result.getPrincipal()).isTrue();
    }

    @Test
    void shouldThrowWhenUpdatingNonExistentEndereco() {
        UUID enderecoId = UUID.randomUUID();
        UUID pessoaId = UUID.randomUUID();
        EnderecoRequestDTO dto = buildDto(TipoEndereco.ENTREGA, false);

        when(enderecoRepository.findByIdAndPessoaIdAndTenantId(enderecoId, pessoaId, TENANT_ID))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> enderecoService.update(enderecoId, pessoaId, dto, TENANT_ID, USER_ID))
                .isInstanceOf(BusinessException.class);
    }
}
