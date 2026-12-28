package com.l.erp.operacoesservice.services.vendas;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.operacoesservice.domain.vendas.Pedido;
import com.l.erp.operacoesservice.domain.vendas.PedidoItem;
import com.l.erp.operacoesservice.domain.vendas.PedidoItemFiscalSnapshot;
import com.l.erp.operacoesservice.domain.vendas.PedidoStatusHistorico;
import com.l.erp.operacoesservice.domain.estoque.enumerators.OrigemMovimentoEstoque;
import com.l.erp.operacoesservice.domain.estoque.enumerators.TipoMovimentoEstoque;
import com.l.erp.operacoesservice.domain.vendas.enumerators.ModalidadeFrete;
import com.l.erp.operacoesservice.domain.vendas.enumerators.StatusPedido;
import com.l.erp.operacoesservice.domain.vendas.enumerators.TipoItemPedido;
import com.l.erp.operacoesservice.infra.client.CadastroServiceClient;
import com.l.erp.operacoesservice.infra.client.FiscalServiceClient;
import com.l.erp.operacoesservice.repository.vendas.PedidoItemFiscalSnapshotRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoItemRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoRepository;
import com.l.erp.operacoesservice.repository.vendas.PedidoStatusHistoricoRepository;
import com.l.erp.operacoesservice.services.estoque.EstoqueService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * CRUD do orçamento, máquina de estados e validações de negócio do O2C (spec/modulos/o2c-vendas/o2c-vendas.md §4/§7/§8, Fase 3).
 *
 * <p>ponytail: item sem {@code precoUnitario} informado é resolvido via motor de preço
 * (spec/modulos/precos/motor-resolucao-preco.md, {@link CadastroServiceClient#resolverPreco}); a validação em lote de
 * referências do pedido é feita em lote (§7).</p>
 */
@Service
public class PedidoService {

    private static final Map<StatusPedido, Set<StatusPedido>> TRANSICOES_VALIDAS = Map.of(
            StatusPedido.ORCAMENTO, Set.of(StatusPedido.CONFIRMADO, StatusPedido.BLOQUEADO_CREDITO, StatusPedido.CANCELADO),
            StatusPedido.BLOQUEADO_CREDITO, Set.of(StatusPedido.CONFIRMADO, StatusPedido.ORCAMENTO, StatusPedido.CANCELADO),
            StatusPedido.CONFIRMADO, Set.of(StatusPedido.EXPEDIDO, StatusPedido.CANCELADO),
            StatusPedido.EXPEDIDO, Set.of(StatusPedido.FATURADO, StatusPedido.CANCELADO),
            StatusPedido.FATURADO, Set.of(),
            StatusPedido.CANCELADO, Set.of()
    );

    private static final Set<StatusPedido> STATUS_EXPOSICAO_CREDITO =
            Set.of(StatusPedido.CONFIRMADO, StatusPedido.EXPEDIDO);

    private final PedidoRepository pedidoRepository;
    private final PedidoItemRepository pedidoItemRepository;
    private final PedidoStatusHistoricoRepository pedidoStatusHistoricoRepository;
    private final PedidoItemFiscalSnapshotRepository pedidoItemFiscalSnapshotRepository;
    private final PedidoNumeroService pedidoNumeroService;
    private final ApplicationEventPublisher eventPublisher;
    private final CadastroServiceClient cadastroServiceClient;
    private final FiscalServiceClient fiscalServiceClient;
    private final EstoqueService estoqueService;

    public PedidoService(PedidoRepository pedidoRepository,
                          PedidoItemRepository pedidoItemRepository,
                          PedidoStatusHistoricoRepository pedidoStatusHistoricoRepository,
                          PedidoItemFiscalSnapshotRepository pedidoItemFiscalSnapshotRepository,
                          PedidoNumeroService pedidoNumeroService,
                          ApplicationEventPublisher eventPublisher,
                          CadastroServiceClient cadastroServiceClient,
                          FiscalServiceClient fiscalServiceClient,
                          EstoqueService estoqueService) {
        this.pedidoRepository = pedidoRepository;
        this.pedidoItemRepository = pedidoItemRepository;
        this.pedidoStatusHistoricoRepository = pedidoStatusHistoricoRepository;
        this.pedidoItemFiscalSnapshotRepository = pedidoItemFiscalSnapshotRepository;
        this.pedidoNumeroService = pedidoNumeroService;
        this.eventPublisher = eventPublisher;
        this.cadastroServiceClient = cadastroServiceClient;
        this.fiscalServiceClient = fiscalServiceClient;
        this.estoqueService = estoqueService;
    }

    // ---------------------------------------------------------------- criação do orçamento (§7)

    @Transactional
    public Pedido criarOrcamento(Pedido pedido, List<PedidoItem> itens, Long tenantId, UUID userId) {
        if (itens == null || itens.isEmpty()) {
            throw new BusinessException(Constants.PEDIDO_SEM_ITENS, HttpStatus.BAD_REQUEST);
        }
        aplicarCabecalhoPadrao(pedido);

        validarReferencias(pedido, itens, tenantId, userId);
        validarItensSemDuplicidade(itens);
        Instant agora = Instant.now();
        for (PedidoItem item : itens) {
            resolverPrecoEValidarItem(item, pedido.getClienteId(), tenantId, userId, agora);
        }

        pedido.setTenantId(tenantId);
        pedido.setNumero(pedidoNumeroService.proximoNumero(tenantId));
        pedido.setStatus(StatusPedido.ORCAMENTO);
        pedido.setCreatedAt(agora);
        pedido.setCreatedBy(userId);
        recalcularTotaisDosItens(pedido, itens);

        Pedido salvo = pedidoRepository.save(pedido);
        for (PedidoItem item : itens) {
            item.setPedido(salvo);
        }
        pedidoItemRepository.saveAll(itens);

        registrarHistorico(salvo, null, StatusPedido.ORCAMENTO, null, userId, agora);
        return salvo;
    }

    /**
     * Valida as referências do pedido numa chamada só ao cadastro-service (existem e estão ativas) e resolve o tipo
     * (mercadoria/serviço) de cada item — precisa acontecer antes da validação de item, que já espera tipoItem
     * setado. Tipo nunca vem do request: o cadastro-service é a fonte única de verdade.
     */
    private void validarReferencias(Pedido cabecalho, List<PedidoItem> itens, Long tenantId, UUID userId) {
        CadastroServiceClient.Referencias refs = validarCadastros(cabecalho.getClienteId(),
                itens.stream().map(PedidoItem::getProdutoId).distinct().toList(), cabecalho.getVendedorId(),
                cabecalho.getCondicaoPagamentoId(), cabecalho.getTransportadoraId(), cabecalho.getDepositoId(),
                tenantId, userId);
        Map<UUID, CadastroServiceClient.ProdutoReferencia> produtos = refs.produtos().stream()
                .collect(java.util.stream.Collectors.toMap(CadastroServiceClient.ProdutoReferencia::id, p -> p));
        for (PedidoItem item : itens) {
            CadastroServiceClient.ProdutoReferencia ref = produtos.get(item.getProdutoId());
            if (ref == null) {
                throw new BusinessException(
                        String.format(Constants.PEDIDO_PRODUTO_NAO_ENCONTRADO, item.getProdutoId()), HttpStatus.BAD_REQUEST);
            }
            if (Boolean.FALSE.equals(ref.ativo())) {
                throw new BusinessException(String.format(Constants.PEDIDO_PRODUTO_INATIVO, ref.nome()), HttpStatus.BAD_REQUEST);
            }
            item.setTipoItem(TipoItemPedido.valueOf(ref.tipo()));
            if (item.getTipoItem() == TipoItemPedido.SERVICO
                    && (ref.codigoServico() == null || ref.codigoServico().isBlank())) {
                throw new BusinessException(
                        String.format(Constants.PEDIDO_SERVICO_SEM_CODIGO, ref.nome()), HttpStatus.BAD_REQUEST);
            }
        }
    }

    /** Cliente e referências opcionais informadas; usado na criação/edição, confirmação e expedição (§7). */
    private CadastroServiceClient.Referencias validarCadastros(UUID clienteId, List<UUID> produtoIds, UUID vendedorId,
            UUID condicaoPagamentoId, UUID transportadoraId, UUID depositoId, Long tenantId, UUID userId) {
        CadastroServiceClient.Referencias refs = cadastroServiceClient.validarReferencias(
                new CadastroServiceClient.ReferenciasRequest(clienteId == null ? List.of() : List.of(clienteId),
                        produtoIds, vendedorId, condicaoPagamentoId, transportadoraId, depositoId),
                tenantId, userId);
        if (clienteId != null) {
            CadastroServiceClient.ClienteReferencia cliente = refs.clientes().stream()
                    .filter(c -> clienteId.equals(c.id())).findFirst()
                    .orElseThrow(() -> new BusinessException(Constants.CLIENTE_NOT_FOUND, HttpStatus.BAD_REQUEST));
            if (Boolean.FALSE.equals(cliente.ativo())) {
                throw new BusinessException(Constants.PEDIDO_CLIENTE_INATIVO, HttpStatus.BAD_REQUEST);
            }
        }
        if (!refs.invalidas().isEmpty()) {
            throw new BusinessException(String.format(Constants.PEDIDO_REFERENCIA_INVALIDA,
                    String.join(", ", refs.invalidas())), HttpStatus.BAD_REQUEST);
        }
        return refs;
    }

    private void validarItensSemDuplicidade(List<PedidoItem> itens) {
        Set<UUID> produtos = new HashSet<>();
        for (PedidoItem item : itens) {
            if (!produtos.add(item.getProdutoId())) {
                throw new BusinessException(
                        String.format(Constants.PEDIDO_ITEM_PRODUTO_DUPLICADO, item.getProdutoId()),
                        HttpStatus.BAD_REQUEST);
            }
        }
    }

    /**
     * Motor de preço (spec/modulos/precos/motor-resolucao-preco.md) — item sem {@code precoUnitario} informado é
     * resolvido via {@link CadastroServiceClient#resolverPreco} (cascata CLIENTE→GRUPO→PADRAO); sem
     * preço vigente em nenhum nível, mesmo erro de antes ("sem preço vigente"). precoUnitario
     * informado continua sendo tratado como override manual — resolver nunca é chamado nesse caso.
     */
    private void resolverPrecoEValidarItem(PedidoItem item, UUID clienteId, Long tenantId, UUID userId, Instant agora) {
        if (item.getTipoItem() == null) {
            throw new BusinessException(
                    String.format(Constants.PEDIDO_ITEM_SEM_TIPO, item.getProdutoId()), HttpStatus.BAD_REQUEST);
        }
        if (item.getQuantidade() == null || item.getQuantidade().signum() <= 0) {
            throw new BusinessException(Constants.PEDIDO_ITEM_QUANTIDADE_INVALIDA, HttpStatus.BAD_REQUEST);
        }

        if (item.getPrecoUnitario() != null) {
            item.setPrecoManual(true);
        } else {
            aplicarPrecoResolvido(item, clienteId, tenantId, userId);
        }

        BigDecimal desconto = item.getDesconto() != null ? item.getDesconto() : BigDecimal.ZERO;
        BigDecimal bruto = item.getQuantidade().multiply(item.getPrecoUnitario());
        if (desconto.signum() < 0 || desconto.compareTo(bruto) >= 0) {
            throw new BusinessException(Constants.PEDIDO_ITEM_DESCONTO_INVALIDO, HttpStatus.BAD_REQUEST);
        }
        item.setDesconto(desconto);
        item.setValorTotal(bruto.subtract(desconto));
        item.setTenantId(tenantId);
        item.setCreatedAt(agora);
        item.setCreatedBy(userId);
    }

    private void aplicarPrecoResolvido(PedidoItem item, UUID clienteId, Long tenantId, UUID userId) {
        CadastroServiceClient.PrecoResolvidoRef resolvido =
                cadastroServiceClient.resolverPreco(item.getProdutoId(), clienteId, tenantId, userId);
        if (resolvido == null) {
            CadastroServiceClient.ProdutoRef produto = cadastroServiceClient.buscarProduto(item.getProdutoId(), tenantId, userId);
            throw new BusinessException(
                    String.format(Constants.PEDIDO_ITEM_SEM_PRECO, produto.nome()), HttpStatus.BAD_REQUEST);
        }
        item.setPrecoUnitario(resolvido.preco());
        item.setPrecoTabela(resolvido.preco());
        item.setTabelaPrecoId(resolvido.tabelaPrecoId());
        item.setOrigemPreco(resolvido.origem());
        item.setPrecoManual(false);
    }

    private void recalcularTotaisDosItens(Pedido pedido, List<PedidoItem> itens) {
        BigDecimal valorItens = BigDecimal.ZERO;
        BigDecimal valorDesconto = BigDecimal.ZERO;
        for (PedidoItem item : itens) {
            valorItens = valorItens.add(item.getQuantidade().multiply(item.getPrecoUnitario()));
            valorDesconto = valorDesconto.add(item.getDesconto());
        }
        pedido.setValorItens(valorItens);
        pedido.setValorDesconto(valorDesconto);
        recalcularValorTotal(pedido);
    }

    /** valor_total = valor_itens - valor_desconto + valor_frete (spec §3.1). */
    private void recalcularValorTotal(Pedido pedido) {
        BigDecimal valorFrete = pedido.getValorFrete() != null ? pedido.getValorFrete() : BigDecimal.ZERO;
        pedido.setValorTotal(pedido.getValorItens().subtract(pedido.getValorDesconto()).add(valorFrete));
    }

    // ---------------------------------------------------------------- transições de estado (§4)

    @Transactional
    public Pedido confirmar(UUID pedidoId, Long tenantId, UUID userId, boolean temPermissaoSemLimite) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        StatusPedido statusAtual = pedido.getStatus();
        if (statusAtual != StatusPedido.ORCAMENTO && statusAtual != StatusPedido.BLOQUEADO_CREDITO) {
            throw transicaoInvalida(statusAtual, StatusPedido.CONFIRMADO);
        }
        if (pedido.getCondicaoPagamentoId() == null) {
            throw new BusinessException(Constants.PEDIDO_CONDICAO_PAGAMENTO_OBRIGATORIA, HttpStatus.BAD_REQUEST);
        }
        if (pedido.getDataValidade() != null && pedido.getDataValidade().isBefore(LocalDate.now())) {
            throw new BusinessException(
                    String.format(Constants.PEDIDO_ORCAMENTO_EXPIRADO, pedido.getDataValidade()),
                    HttpStatus.BAD_REQUEST);
        }

        validarCadastros(pedido.getClienteId(), List.of(), null, pedido.getCondicaoPagamentoId(), null, null,
                tenantId, userId);

        // ponytail: exposição soma só pedidos locais (CONFIRMADO/EXPEDIDO ainda não faturados); o AR
        // do financeiro-service (§7) entra na soma quando esse serviço existir — hoje não existe no
        // monorepo.
        BigDecimal limiteCredito = cadastroServiceClient.buscarLimiteCredito(pedido.getClienteId(), tenantId, userId);
        BigDecimal exposicaoLocal = pedidoRepository.somaValorTotalPorStatus(
                tenantId, pedido.getClienteId(), STATUS_EXPOSICAO_CREDITO, pedido.getId());
        BigDecimal exposicao = pedido.getValorTotal().add(exposicaoLocal);
        boolean estourouLimite = limiteCredito != null && exposicao.compareTo(limiteCredito) > 0;

        Instant agora = Instant.now();
        if (estourouLimite && !temPermissaoSemLimite) {
            pedido.setStatus(StatusPedido.BLOQUEADO_CREDITO);
            pedido.setUpdatedAt(agora);
            pedido.setLastUpdatedBy(userId);
            pedidoRepository.save(pedido);
            registrarHistorico(pedido, statusAtual, StatusPedido.BLOQUEADO_CREDITO,
                    String.format(Constants.PEDIDO_BLOQUEADO_CREDITO_MOTIVO, exposicao, limiteCredito),
                    userId, agora);
            return pedido;
        }

        String motivo = estourouLimite
                ? String.format(Constants.PEDIDO_CONFIRMADO_COM_BYPASS_MOTIVO, exposicao, limiteCredito)
                : null;
        pedido.setStatus(StatusPedido.CONFIRMADO);
        pedido.setDataConfirmacao(agora);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, statusAtual, StatusPedido.CONFIRMADO, motivo, userId, agora);
        eventPublisher.publishEvent(new PedidoConfirmadoEvent(pedido, pedidoItemRepository.findAllByPedidoId(pedido.getId())));
        return pedido;
    }

    @Transactional
    public Pedido reabrir(UUID pedidoId, Long tenantId, UUID userId) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        validarTransicao(pedido.getStatus(), StatusPedido.ORCAMENTO);

        StatusPedido statusAnterior = pedido.getStatus();
        Instant agora = Instant.now();
        pedido.setStatus(StatusPedido.ORCAMENTO);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, statusAnterior, StatusPedido.ORCAMENTO, null, userId, agora);
        return pedido;
    }

    @Transactional
    public Pedido expedir(UUID pedidoId, Long tenantId, UUID userId, UUID depositoId, UUID transportadoraId,
                           BigDecimal valorFrete, ModalidadeFrete modalidadeFrete) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        if (somenteServicos(pedido)) {
            throw new BusinessException(Constants.PEDIDO_EXPEDICAO_SO_MERCADORIA, HttpStatus.BAD_REQUEST);
        }
        validarTransicao(pedido.getStatus(), StatusPedido.EXPEDIDO);
        if (depositoId == null) {
            throw new BusinessException(Constants.PEDIDO_DEPOSITO_OBRIGATORIO, HttpStatus.BAD_REQUEST);
        }
        ModalidadeFrete modalidade = modalidadeFrete != null ? modalidadeFrete : pedido.getModalidadeFrete();
        if (modalidade != ModalidadeFrete.SEM_FRETE && transportadoraId == null) {
            throw new BusinessException(Constants.PEDIDO_TRANSPORTADORA_OBRIGATORIA, HttpStatus.BAD_REQUEST);
        }

        validarCadastros(null, List.of(), null, null, transportadoraId, depositoId, tenantId, userId);

        StatusPedido statusAnterior = pedido.getStatus();
        Instant agora = Instant.now();
        pedido.setDepositoId(depositoId);
        pedido.setTransportadoraId(transportadoraId);
        pedido.setModalidadeFrete(modalidade);
        pedido.setValorFrete(valorFrete);
        recalcularValorTotal(pedido);
        pedido.setStatus(StatusPedido.EXPEDIDO);
        pedido.setDataExpedicao(agora);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, statusAnterior, StatusPedido.EXPEDIDO, null, userId, agora);

        // baixa de estoque in-process (SAIDA_VENDA), só pros itens MERCADORIA (item SERVICO nunca
        // movimenta estoque, D2/RN-EST-01); mesma transação (§7-expedição).
        List<PedidoItem> itensMercadoria = itensMercadoria(pedido.getId());
        if (!itensMercadoria.isEmpty()) {
            estoqueService.registrarMovimento(new EstoqueService.MovimentoRequisicao(tenantId, userId,
                    TipoMovimentoEstoque.SAIDA_VENDA, OrigemMovimentoEstoque.PEDIDO_VENDA, pedido.getId(),
                    depositoId, agora, null, null, null, null, linhasDoEstoque(itensMercadoria)));
        }
        return pedido;
    }

    @Transactional
    public FaturamentoResultado faturar(UUID pedidoId, Long tenantId, UUID userId) {
        return faturar(pedidoId, tenantId, userId, null);
    }

    /**
     * {@code estabelecimentoId} escolhe o emitente da nota (matriz ou filial própria); sem ele vale o estabelecimento
     * do depósito da expedição e, não havendo, o próprio. Serve pra mercadoria e pra serviço.
     */
    @Transactional
    public FaturamentoResultado faturar(UUID pedidoId, Long tenantId, UUID userId, UUID estabelecimentoId) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        if (estabelecimentoId != null) {
            pedido.setEstabelecimentoId(estabelecimentoId);
        }
        if (pedido.getCondicaoPagamentoId() == null) {
            throw new BusinessException(Constants.PEDIDO_CONDICAO_PAGAMENTO_OBRIGATORIA, HttpStatus.BAD_REQUEST);
        }
        // Pedido só-serviço fatura direto de CONFIRMADO (D3, spec/modulos/o2c-vendas/o2c-vendas.md) — não passa por
        // EXPEDIDO porque não existe estoque pra dar baixa. Pedido com mercadoria segue a tabela normal.
        boolean faturamentoDiretoDeServico = pedido.getStatus() == StatusPedido.CONFIRMADO && somenteServicos(pedido);
        if (!faturamentoDiretoDeServico) {
            validarTransicao(pedido.getStatus(), StatusPedido.FATURADO);
        }

        List<ParcelaDefinicao> parcelasDefinicao =
                cadastroServiceClient.buscarParcelas(pedido.getCondicaoPagamentoId(), tenantId, userId);
        BigDecimal somaPercentuais = parcelasDefinicao.stream()
                .map(ParcelaDefinicao::percentual)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        if (somaPercentuais.compareTo(BigDecimal.valueOf(100)) != 0) {
            throw new BusinessException(
                    String.format(Constants.PEDIDO_PARCELAS_PERCENTUAL_INVALIDO, somaPercentuais),
                    HttpStatus.BAD_REQUEST);
        }

        StatusPedido statusAnterior = pedido.getStatus();
        Instant agora = Instant.now();

        // D4: agregado de POST /fiscal/calcular por item (fiscal-service) — valorTotalNf é a base da
        // nota fiscal (spec/modulos/o2c-vendas/o2c-vendas.md §8). Grava também o snapshot fiscal por
        // item (spec/modulos/emissao-fiscal/emissao-fiscal.md §3 item 11), que alimenta a emissão da
        // NF-e mais tarde sem precisar recalcular o que já foi faturado.
        ResultadoFiscalAgregado fiscal = calcularFiscal(pedido, tenantId, userId, agora);

        LocalDate dataFaturamento = LocalDate.now();
        pedido.setStatus(StatusPedido.FATURADO);
        pedido.setDataFaturamento(agora);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        BigDecimal valorTotalNf = pedido.getValorTotal()
                .add(fiscal.valorIbs()).add(fiscal.valorCbs()).add(fiscal.valorIs()).add(fiscal.valorIss());
        pedido.setValorTotalNf(valorTotalNf);
        pedido.setValorIbs(fiscal.valorIbs());
        pedido.setValorCbs(fiscal.valorCbs());
        pedido.setValorIs(fiscal.valorIs());
        pedido.setValorIss(fiscal.valorIss());
        pedido.setValorRetencoes(fiscal.valorRetencoes());
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, statusAnterior, StatusPedido.FATURADO, null, userId, agora);

        List<ParcelaFaturamento> parcelas = calcularParcelas(
                valorTotalNf.subtract(fiscal.valorRetencoes()), dataFaturamento, parcelasDefinicao);
        List<PedidoItem> itens = pedidoItemRepository.findAllByPedidoId(pedido.getId());
        eventPublisher.publishEvent(new PedidoFaturadoEvent(pedido, itens, parcelas));
        return new FaturamentoResultado(pedido, parcelas);
    }

    /**
     * D4: chama POST /fiscal/calcular (fiscal-service) por item do pedido e soma o resultado —
     * dataCompetencia = hoje, já que o cálculo só acontece no momento do faturamento (§8). UF/IBGE de
     * destino vêm do endereço fiscal do cliente; UF de origem vem do endereço fiscal do estabelecimento
     * "próprio" do tenant (spec/estabelecimentos-filiais.md §6.1). Grava um
     * {@link PedidoItemFiscalSnapshot} (versão 1, imutável) por item, espelhando o resultado completo
     * do fiscal-service — spec/modulos/emissao-fiscal/emissao-fiscal.md §3 item 11.
     */
    private ResultadoFiscalAgregado calcularFiscal(Pedido pedido, Long tenantId, UUID userId, Instant agora) {
        LocalDate dataCompetencia = LocalDate.now();
        ContextoFiscal ctx = contextoFiscal(pedido, tenantId, userId);
        CadastroServiceClient.EnderecoFiscalRef endereco = ctx.endereco();
        String crt = ctx.crt();
        String ufOrigem = ctx.ufOrigem();
        BigDecimal ibs = BigDecimal.ZERO, cbs = BigDecimal.ZERO, is = BigDecimal.ZERO,
                iss = BigDecimal.ZERO, retencoes = BigDecimal.ZERO;
        List<PedidoItemFiscalSnapshot> snapshots = new ArrayList<>();
        for (PedidoItem item : pedidoItemRepository.findAllByPedidoId(pedido.getId())) {
            CadastroServiceClient.ProdutoRef produto = cadastroServiceClient.buscarProduto(item.getProdutoId(), tenantId, userId);
            FiscalServiceClient.ResultadoFiscalItem r =
                    fiscalServiceClient.calcularItem(item, produto, dataCompetencia, tenantId, endereco, ufOrigem, crt, ctx.indIEDest());
            snapshots.add(criarSnapshot(item, r, tenantId, userId, agora, 1, null));
            ibs = ibs.add(r.valorIbs());
            cbs = cbs.add(r.valorCbs());
            is = is.add(r.valorIs());
            iss = iss.add(r.valorIss());
            retencoes = retencoes.add(r.valorRetencoes());
        }
        pedidoItemFiscalSnapshotRepository.saveAll(snapshots);
        return new ResultadoFiscalAgregado(ibs, cbs, is, iss, retencoes);
    }

    /** Dados de contexto do cálculo fiscal do pedido: endereço do cliente e UF/CRT do emitente. */
    private record ContextoFiscal(CadastroServiceClient.EnderecoFiscalRef endereco, String ufOrigem, String crt, String indIEDest) {
    }

    private ContextoFiscal contextoFiscal(Pedido pedido, Long tenantId, UUID userId) {
        UUID pessoaId = cadastroServiceClient.buscarClientePessoaId(pedido.getClienteId(), tenantId, userId);
        CadastroServiceClient.EnderecoFiscalRef endereco = pessoaId != null
                ? cadastroServiceClient.buscarEnderecoFiscal(pessoaId, tenantId, userId) : null;
        // emitente do pedido: o escolhido no faturamento, senão o do depósito, senão o próprio (matriz)
        CadastroServiceClient.EstabelecimentoProprioRef proprio = cadastroServiceClient.buscarEstabelecimentoEmitente(
                tenantId, userId, pedido.getEstabelecimentoId(), pedido.getDepositoId());
        UUID pessoaIdProprio = proprio != null ? proprio.pessoaId() : null;
        String ufOrigem = proprio != null ? proprio.uf() : null;
        if (ufOrigem == null && pessoaIdProprio != null) {
            CadastroServiceClient.EnderecoFiscalRef enderecoOrigem =
                    cadastroServiceClient.buscarEnderecoFiscal(pessoaIdProprio, tenantId, userId);
            ufOrigem = enderecoOrigem != null ? enderecoOrigem.uf() : null;
        }
        // o endpoint do destinatário exige endereço; sem ele não há UF de destino, logo nem DIFAL
        CadastroServiceClient.DestinatarioEmissaoRef destinatario = endereco == null ? null
                : cadastroServiceClient.buscarDestinatarioEmissao(pessoaId, tenantId, userId);
        return new ContextoFiscal(endereco, ufOrigem, proprio != null ? proprio.crt() : null,
                destinatario == null ? null : destinatario.indicadorIe());
    }

    /**
     * Fallback do reenvio da nota: item de mercadoria em regime normal (Lucro Presumido) cujo snapshot mais
     * recente não tem PIS/COFINS é recalculado com a competência de hoje e grava uma <b>nova versão</b> do snapshot
     * (append-only; a anterior continua no banco) com o motivo em {@code motivo_correcao} e auditoria. A emissão
     * passa a usar a versão mais recente. Se o motor também não calcular PIS/COFINS (Lucro Real, regime especial,
     * competência a partir de 01/03/2027), nada é gravado e a guarda 422 do {@code EmissaoFaturamentoService} segue valendo.
     * Simples/MEI ficam de fora: PIS/COFINS deles não vem do motor. Os totais do pedido não são alterados.
     */
    @Transactional
    public void recalcularSnapshotsSemPisCofins(UUID pedidoId, Long tenantId, UUID userId) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        List<PedidoItem> mercadorias = pedidoItemRepository.findAllByPedidoId(pedidoId).stream()
                .filter(i -> i.getTipoItem() == TipoItemPedido.MERCADORIA).toList();
        if (mercadorias.isEmpty()) {
            return;
        }
        ContextoFiscal ctx = contextoFiscal(pedido, tenantId, userId);
        if (!Constants.REGIME_LUCRO_PRESUMIDO.equals(FiscalServiceClient.regimeDoMotor(ctx.crt()))) {
            return;
        }
        Map<UUID, PedidoItemFiscalSnapshot> ultimos = new java.util.HashMap<>();
        for (PedidoItemFiscalSnapshot s : pedidoItemFiscalSnapshotRepository.findAllByPedidoItemIn(mercadorias)) {
            ultimos.merge(s.getPedidoItem().getId(), s, (a, b) -> versaoDe(a) >= versaoDe(b) ? a : b);
        }
        LocalDate competencia = LocalDate.now();
        Instant agora = Instant.now();
        List<PedidoItemFiscalSnapshot> novos = new ArrayList<>();
        for (PedidoItem item : mercadorias) {
            PedidoItemFiscalSnapshot atual = ultimos.get(item.getId());
            if (atual == null || atual.getCstPisCofins() != null) {
                continue;
            }
            CadastroServiceClient.ProdutoRef produto =
                    cadastroServiceClient.buscarProduto(item.getProdutoId(), tenantId, userId);
            FiscalServiceClient.ResultadoFiscalItem r = fiscalServiceClient.calcularItem(
                    item, produto, competencia, tenantId, ctx.endereco(), ctx.ufOrigem(), ctx.crt(), ctx.indIEDest());
            if (r.cstPisCofins() == null) {
                continue;
            }
            novos.add(criarSnapshot(item, r, tenantId, userId, agora, versaoDe(atual) + 1,
                    String.format(Constants.FISCAL_MOTIVO_RECALCULO_PIS_COFINS, competencia)));
        }
        if (novos.isEmpty()) {
            return;
        }
        pedidoItemFiscalSnapshotRepository.saveAll(novos);
        pedido.setLastUpdatedBy(userId);
        eventPublisher.publishEvent(
                new PedidoAuditoriaEvent(Constants.AUDIT_ACAO_PEDIDO_SNAPSHOT_FISCAL_RECALCULADO, pedido));
    }

    /** Registra em audit.events que o usuário pediu o reenvio da nota (só chamar depois de o reenvio aceito). */
    @Transactional
    public void registrarReenvioNota(Pedido pedido) {
        eventPublisher.publishEvent(new PedidoAuditoriaEvent(Constants.AUDIT_ACAO_PEDIDO_NOTA_REENVIADA, pedido));
    }

    private static int versaoDe(PedidoItemFiscalSnapshot s) {
        return s.getVersao() == null ? 1 : s.getVersao();
    }

    /** Versão 1 no faturamento; versão 2+ (com motivo) só no recálculo do reenvio. */
    private PedidoItemFiscalSnapshot criarSnapshot(PedidoItem item, FiscalServiceClient.ResultadoFiscalItem r,
                                                    Long tenantId, UUID userId, Instant agora, int versao,
                                                    String motivoCorrecao) {
        PedidoItemFiscalSnapshot snapshot = PedidoItemFiscalSnapshot.builder()
                .pedidoItem(item)
                .versao(versao)
                .motivoCorrecao(motivoCorrecao)
                .baseCalculo(r.baseCalculo())
                .valorIbsEstadual(r.valorIbsEstadual())
                .valorIbsMunicipal(r.valorIbsMunicipal())
                .valorIbs(r.valorIbs())
                .valorCbs(r.valorCbs())
                .valorSplitIbs(r.valorSplitIbs())
                .valorSplitCbs(r.valorSplitCbs())
                .valorIcms(r.valorIcms())
                .valorIs(r.valorIs())
                .valorIss(r.valorIss())
                .valorIssRetido(r.valorIssRetido())
                .valorIrrf(r.valorIrrf())
                .valorCsrf(r.valorCsrf())
                .valorInss(r.valorInss())
                .valorCreditoIbs(r.valorCreditoIbs())
                .valorCreditoCbs(r.valorCreditoCbs())
                .regimeAplicado(r.regimeAplicado())
                .cClassTrib(r.cClassTrib())
                .percentualIbsUf(r.percentualIbsUf())
                .percentualIbsMunicipal(r.percentualIbsMunicipal())
                .percentualCbs(r.percentualCbs())
                .percentualReducaoAplicado(r.percentualReducaoAplicado())
                .cfop(r.cfop())
                .cst(r.cst())
                .cstIcms(r.cstIcms())
                .csosn(r.csosn())
                .percentualIcmsNominal(r.percentualIcmsNominal())
                .percentualReducaoBaseIcms(r.percentualReducaoBaseIcms())
                .modalidadeBaseCalculoIcms(r.modalidadeBaseCalculoIcms())
                .percentualFcp(r.percentualFcp())
                .valorFcp(r.valorFcp())
                .percentualIcmsInterestadual(r.percentualIcmsInterestadual())
                .baseCalculoUfDestino(r.baseCalculoUfDestino())
                .baseCalculoFcpUfDestino(r.baseCalculoFcpUfDestino())
                .percentualIcmsUfDestino(r.percentualIcmsUfDestino())
                .percentualFcpUfDestino(r.percentualFcpUfDestino())
                .percentualPartilhaDestino(r.percentualPartilhaDestino())
                .valorIcmsUfDestino(r.valorIcmsUfDestino())
                .valorFcpUfDestino(r.valorFcpUfDestino())
                .valorIcmsUfRemetente(r.valorIcmsUfRemetente())
                .cstPisCofins(r.cstPisCofins())
                .baseCalculoPisCofins(r.baseCalculoPisCofins())
                .percentualPis(r.percentualPis())
                .valorPis(r.valorPis())
                .percentualCofins(r.percentualCofins())
                .valorCofins(r.valorCofins())
                .createdAt(agora)
                .createdBy(userId)
                .build();
        snapshot.setTenantId(tenantId);
        return snapshot;
    }

    @Transactional
    public Pedido cancelar(UUID pedidoId, Long tenantId, UUID userId, String motivo) {
        if (motivo == null || motivo.isBlank()) {
            throw new BusinessException(Constants.PEDIDO_MOTIVO_CANCELAMENTO_OBRIGATORIO, HttpStatus.BAD_REQUEST);
        }
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        validarTransicao(pedido.getStatus(), StatusPedido.CANCELADO);

        StatusPedido statusAnterior = pedido.getStatus();
        Instant agora = Instant.now();
        pedido.setStatus(StatusPedido.CANCELADO);
        pedido.setDataCancelamento(agora);
        pedido.setMotivoCancelamento(motivo);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        pedidoRepository.save(pedido);
        registrarHistorico(pedido, statusAnterior, StatusPedido.CANCELADO, motivo, userId, agora);
        List<PedidoItem> itens = pedidoItemRepository.findAllByPedidoId(pedido.getId());
        eventPublisher.publishEvent(new PedidoCanceladoEvent(pedido, itens));

        // estorno de estoque (ESTORNO_SAIDA_VENDA) só quando o pedido já tinha baixado estoque
        // (estava EXPEDIDO), e só pros itens MERCADORIA — mesma ressalva do expedir() (§7-cancelamento).
        if (statusAnterior == StatusPedido.EXPEDIDO) {
            List<PedidoItem> itensMercadoria = itens.stream()
                    .filter(item -> item.getTipoItem() == TipoItemPedido.MERCADORIA)
                    .toList();
            if (!itensMercadoria.isEmpty()) {
                estoqueService.registrarMovimento(new EstoqueService.MovimentoRequisicao(tenantId, userId,
                        TipoMovimentoEstoque.ESTORNO_SAIDA_VENDA, OrigemMovimentoEstoque.PEDIDO_VENDA,
                        pedido.getId(), pedido.getDepositoId(), agora, null, null, null, null,
                        linhasDoEstoque(itensMercadoria)));
            }
        }
        return pedido;
    }

    // ---------------------------------------------------------------- API/controllers (Fase 4, §5/§10)

    @Transactional
    public Pedido atualizar(UUID pedidoId, Long tenantId, UUID userId, Pedido dados, List<PedidoItem> itens) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        if (pedido.getStatus() != StatusPedido.ORCAMENTO) {
            throw new BusinessException(Constants.PEDIDO_UPDATE_SO_ORCAMENTO, HttpStatus.BAD_REQUEST);
        }
        if (itens.isEmpty()) {
            throw new BusinessException(Constants.PEDIDO_SEM_ITENS, HttpStatus.BAD_REQUEST);
        }

        pedido.setClienteId(dados.getClienteId());
        pedido.setVendedorId(dados.getVendedorId());
        pedido.setCondicaoPagamentoId(dados.getCondicaoPagamentoId());
        pedido.setDataEmissao(dados.getDataEmissao());
        pedido.setDataValidade(dados.getDataValidade());
        pedido.setModalidadeFrete(dados.getModalidadeFrete());
        pedido.setObservacao(dados.getObservacao());
        aplicarCabecalhoPadrao(pedido);

        // dados (e não pedido): transportadora/depósito não são alterados aqui, só o que veio na edição é validado.
        validarReferencias(dados, itens, tenantId, userId);
        validarItensSemDuplicidade(itens);
        Map<UUID, PedidoItem> existentesPorProduto = pedidoItemRepository.findAllByPedidoId(pedidoId).stream()
                .collect(java.util.stream.Collectors.toMap(PedidoItem::getProdutoId, item -> item));
        Instant agora = Instant.now();
        for (PedidoItem item : itens) {
            PedidoItem existente = existentesPorProduto.get(item.getProdutoId());
            // ponytail: o front sempre reenvia o precoUnitario atual do item ao editar o pedido; se o
            // valor não mudou em relação ao item existente (e ele não era override manual), trata como
            // "ainda resolvido pelo motor" e deixa reresolver fresco — senão qualquer edição não
            // relacionada congela o preço antigo em precoManual=true e recalcularPrecos() nunca mais
            // atualiza esse item.
            if (existente != null && !Boolean.TRUE.equals(existente.getPrecoManual())
                    && item.getPrecoUnitario() != null && existente.getPrecoUnitario() != null
                    && item.getPrecoUnitario().compareTo(existente.getPrecoUnitario()) == 0) {
                item.setPrecoUnitario(null);
            }
            resolverPrecoEValidarItem(item, pedido.getClienteId(), tenantId, userId, agora);
        }

        pedidoItemRepository.deleteAllByPedidoId(pedidoId);
        // ponytail: deleteAllByPedidoId (derivado sem @Modifying) agenda EntityDeleteAction, que o
        // Hibernate só executa no flush — e DEPOIS dos inserts do saveAll abaixo. Sem o flush aqui,
        // o insert do item reeditado roda antes do delete do item antigo do mesmo produto e bate na
        // uq_pedido_item_pedido_produto.
        pedidoItemRepository.flush();
        for (PedidoItem item : itens) {
            item.setPedido(pedido);
        }
        pedidoItemRepository.saveAll(itens);
        recalcularTotaisDosItens(pedido, itens);
        pedido.setUpdatedAt(agora);
        pedido.setLastUpdatedBy(userId);
        return pedidoRepository.save(pedido);
    }

    /** Reaplica o motor de preço (CLIENTE→GRUPO→PADRAO) nos itens sem override manual do orçamento. */
    @Transactional
    public Pedido recalcularPrecos(UUID pedidoId, Long tenantId, UUID userId) {
        Pedido pedido = buscarPedido(pedidoId, tenantId);
        if (pedido.getStatus() != StatusPedido.ORCAMENTO) {
            throw new BusinessException(Constants.PEDIDO_RECALCULO_SO_ORCAMENTO, HttpStatus.BAD_REQUEST);
        }
        List<PedidoItem> itens = pedidoItemRepository.findAllByPedidoId(pedidoId);
        for (PedidoItem item : itens) {
            if (Boolean.TRUE.equals(item.getPrecoManual())) {
                continue;
            }
            aplicarPrecoResolvido(item, pedido.getClienteId(), tenantId, userId);
            BigDecimal desconto = item.getDesconto() != null ? item.getDesconto() : BigDecimal.ZERO;
            item.setValorTotal(item.getQuantidade().multiply(item.getPrecoUnitario()).subtract(desconto));
        }
        pedidoItemRepository.saveAll(itens);
        recalcularTotaisDosItens(pedido, itens);
        pedido.setUpdatedAt(Instant.now());
        pedido.setLastUpdatedBy(userId);
        return pedidoRepository.save(pedido);
    }

    @Transactional(readOnly = true)
    public Pedido buscarPorId(UUID pedidoId, Long tenantId) {
        return buscarPedido(pedidoId, tenantId);
    }

    @Transactional(readOnly = true)
    public Page<Pedido> listar(Long tenantId, StatusPedido status, UUID clienteId, UUID vendedorId, Long numero,
                                LocalDate dataEmissaoDe, LocalDate dataEmissaoAte, Pageable pageable) {
        return pedidoRepository.buscarComFiltros(
                tenantId, status, clienteId, vendedorId, numero, dataEmissaoDe, dataEmissaoAte, pageable);
    }

    @Transactional(readOnly = true)
    public List<PedidoItem> listarItens(UUID pedidoId) {
        return pedidoItemRepository.findAllByPedidoId(pedidoId);
    }

    @Transactional(readOnly = true)
    public List<PedidoStatusHistorico> listarHistorico(UUID pedidoId) {
        return pedidoStatusHistoricoRepository.findAllByPedidoIdOrderByCreatedAtAsc(pedidoId);
    }

    // ---------------------------------------------------------------- parcelas do faturamento (§8)

    /**
     * Arredonda cada parcela a 2 casas (HALF_UP); o resto do arredondamento vai inteiro na última
     * parcela — a soma das parcelas é sempre exatamente igual a {@code valorTotal}.
     */
    static List<ParcelaFaturamento> calcularParcelas(BigDecimal valorTotal, LocalDate dataFaturamento,
                                                       List<ParcelaDefinicao> definicoes) {
        List<ParcelaFaturamento> parcelas = new ArrayList<>();
        BigDecimal somaCalculada = BigDecimal.ZERO;
        for (int i = 0; i < definicoes.size(); i++) {
            ParcelaDefinicao def = definicoes.get(i);
            boolean ultima = i == definicoes.size() - 1;
            BigDecimal valor = ultima
                    ? valorTotal.subtract(somaCalculada).setScale(2, RoundingMode.HALF_UP)
                    : valorTotal.multiply(def.percentual()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
            if (!ultima) {
                somaCalculada = somaCalculada.add(valor);
            }
            parcelas.add(new ParcelaFaturamento(def.numero(), dataFaturamento.plusDays(def.diasPrazo()), valor,
                    def.formaPagamento()));
        }
        return parcelas;
    }

    // ---------------------------------------------------------------- helpers

    /** Data de emissão default, validade x emissão e modalidade de frete default (§7). */
    private void aplicarCabecalhoPadrao(Pedido pedido) {
        if (pedido.getDataEmissao() == null) {
            pedido.setDataEmissao(LocalDate.now());
        }
        if (pedido.getDataValidade() != null && pedido.getDataValidade().isBefore(pedido.getDataEmissao())) {
            throw new BusinessException(Constants.PEDIDO_DATA_VALIDADE_INVALIDA, HttpStatus.BAD_REQUEST);
        }
        if (pedido.getModalidadeFrete() == null) {
            pedido.setModalidadeFrete(ModalidadeFrete.SEM_FRETE);
        }
    }

    private Pedido buscarPedido(UUID pedidoId, Long tenantId) {
        return pedidoRepository.findByIdAndTenantId(pedidoId, tenantId)
                .orElseThrow(() -> new BusinessException(Constants.PEDIDO_NOT_FOUND, HttpStatus.BAD_REQUEST));
    }

    /** true se nenhum item do pedido é MERCADORIA — pedido só-serviço pula expedição (D3). */
    private boolean somenteServicos(Pedido pedido) {
        return pedidoItemRepository.findAllByPedidoId(pedido.getId()).stream()
                .noneMatch(item -> item.getTipoItem() == TipoItemPedido.MERCADORIA);
    }

    private List<PedidoItem> itensMercadoria(UUID pedidoId) {
        return pedidoItemRepository.findAllByPedidoId(pedidoId).stream()
                .filter(item -> item.getTipoItem() == TipoItemPedido.MERCADORIA)
                .toList();
    }

    /** RN-EST-01: só MERCADORIA movimenta estoque; SERVICO nunca entra numa linha de movimento. */
    private List<EstoqueService.MovimentoRequisicao.Linha> linhasDoEstoque(List<PedidoItem> itensMercadoria) {
        return itensMercadoria.stream()
                .map(item -> new EstoqueService.MovimentoRequisicao.Linha(
                        item.getProdutoId(), item.getQuantidade(), item.getPrecoUnitario()))
                .toList();
    }

    private void validarTransicao(StatusPedido origem, StatusPedido destino) {
        if (!TRANSICOES_VALIDAS.getOrDefault(origem, Set.of()).contains(destino)) {
            throw transicaoInvalida(origem, destino);
        }
    }

    private BusinessException transicaoInvalida(StatusPedido origem, StatusPedido destino) {
        return new BusinessException(
                String.format(Constants.PEDIDO_TRANSICAO_INVALIDA, origem, destino), HttpStatus.BAD_REQUEST);
    }

    private void registrarHistorico(Pedido pedido, StatusPedido statusDe, StatusPedido statusPara, String motivo,
                                     UUID userId, Instant agora) {
        PedidoStatusHistorico historico = PedidoStatusHistorico.builder()
                .pedido(pedido)
                .statusDe(statusDe)
                .statusPara(statusPara)
                .motivo(motivo)
                .createdAt(agora)
                .createdBy(userId)
                .build();
        historico.setTenantId(pedido.getTenantId());
        pedidoStatusHistoricoRepository.save(historico);
    }

    // ---------------------------------------------------------------- tipos auxiliares (§8)

    /** Parcela da condição de pagamento (CondicaoPagamentoParcela, obtida via API do cadastro-service). */
    public record ParcelaDefinicao(Integer numero, Integer diasPrazo, BigDecimal percentual, String formaPagamento) {
    }

    /** Parcela calculada no faturamento — base do payload do evento venda.pedido.faturado (§8, Fase 5). */
    public record ParcelaFaturamento(Integer numero, LocalDate dataVencimento, BigDecimal valor, String formaPagamento) {
    }

    public record FaturamentoResultado(Pedido pedido, List<ParcelaFaturamento> parcelas) {
    }

    /** Agregado das chamadas a POST /fiscal/calcular por item (D4, §8). */
    public record ResultadoFiscalAgregado(BigDecimal valorIbs, BigDecimal valorCbs, BigDecimal valorIs,
                                           BigDecimal valorIss, BigDecimal valorRetencoes) {
        public static ResultadoFiscalAgregado zero() {
            return new ResultadoFiscalAgregado(BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO);
        }
    }
}
