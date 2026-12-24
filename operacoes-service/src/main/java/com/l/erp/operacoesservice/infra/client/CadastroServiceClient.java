package com.l.erp.operacoesservice.infra.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.operacoesservice.services.vendas.PedidoService.ParcelaDefinicao;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriBuilder;

import java.math.BigDecimal;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Client HTTP pro cadastro-service via Eureka (RestClientConfig, spec/modulos/o2c-vendas/o2c-vendas.md §2/§6):
 * limite de crédito do cliente (usado em confirmar()) e parcelas da condição de pagamento
 * (usadas em faturar()). Repassa os mesmos headers internos que o gateway injeta.
 */
@Component
public class CadastroServiceClient {

    private static final Logger log = LoggerFactory.getLogger(CadastroServiceClient.class);

    private final RestClient restClient;

    @Value("${internal.gateway.secret}")
    private String internalSecret;

    public CadastroServiceClient(@LoadBalanced RestClient.Builder restClientBuilder,
                                  @Value("${cadastro-service.url}") String baseUrl) {
        this.restClient = restClientBuilder.baseUrl(baseUrl).build();
    }

    public BigDecimal buscarLimiteCredito(UUID clienteId, Long tenantId, UUID userId) {
        ClienteRef cliente = buscarCliente(clienteId, tenantId, userId);
        return cliente != null && cliente.limiteCredito() != null ? cliente.limiteCredito() : BigDecimal.ZERO;
    }

    // Fase 5: cliente_pessoa_id do payload do evento venda.pedido.faturado (spec/modulos/o2c-vendas/o2c-vendas.md §8).
    public UUID buscarClientePessoaId(UUID clienteId, Long tenantId, UUID userId) {
        ClienteRef cliente = buscarCliente(clienteId, tenantId, userId);
        return cliente != null ? cliente.pessoaId() : null;
    }

    private ClienteRef buscarCliente(UUID clienteId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri("/api/v1/clientes/{id}", clienteId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(ClienteRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new BusinessException(Constants.CLIENTE_NOT_FOUND, HttpStatus.BAD_REQUEST);
        }
    }

    public List<ParcelaDefinicao> buscarParcelas(UUID condicaoPagamentoId, Long tenantId, UUID userId) {
        try {
            ParcelasEnvelope envelope = restClient.get()
                    .uri("/api/v1/cond-pagamentos/{id}/parcelas", condicaoPagamentoId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(ParcelasEnvelope.class);
            List<ParcelaRef> parcelas = envelope != null && envelope._embedded() != null
                    ? envelope._embedded().parcelas() : List.of();
            return parcelas.stream()
                    .map(p -> new ParcelaDefinicao(p.numeroParcela(), p.diasPrazo(), p.percentual(), p.formaPagamento()))
                    .toList();
        } catch (HttpClientErrorException.NotFound e) {
            throw new BusinessException(Constants.COND_PAG_NOT_FOUND, HttpStatus.BAD_REQUEST);
        }
    }

    // Motor de preço (spec/modulos/precos/motor-resolucao-preco.md) — cascata CLIENTE→GRUPO→PADRAO. clienteId nulo
    // é válido (pedido sem cliente ainda não deveria chegar aqui, mas a cascata cai direto pro PADRAO).
    public PrecoResolvidoRef resolverPreco(UUID produtoId, UUID clienteId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> {
                        var uri = uriBuilder.path("/api/v1/precos/resolver").queryParam("produtoId", produtoId);
                        if (clienteId != null) {
                            uri = uri.queryParam("clienteId", clienteId);
                        }
                        return uri.build();
                    })
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(PrecoResolvidoRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PrecoResolvidoRef(UUID tabelaPrecoId, String origem, BigDecimal preco) {
    }

    /** Existência/atividade de cliente e produtos numa chamada só (spec o2c-vendas §7). Id inexistente não volta. */
    public Referencias validarReferencias(ReferenciasRequest request, Long tenantId, UUID userId) {
        try {
            return restClient.post()
                    .uri("/api/v1/interno/referencias/validar")
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .body(request)
                    .retrieve()
                    .body(Referencias.class);
        } catch (HttpServerErrorException e) {
            throw new BusinessException(Constants.CADASTRO_SERVICE_INDISPONIVEL, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    public record ReferenciasRequest(List<UUID> clienteIds, List<UUID> produtoIds, UUID vendedorId,
                                     UUID condicaoPagamentoId, UUID transportadoraId, UUID depositoId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Referencias(List<ClienteReferencia> clientes, List<ProdutoReferencia> produtos,
                              List<String> invalidas) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ClienteReferencia(UUID id, Boolean ativo) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProdutoReferencia(UUID id, Boolean ativo, String tipo, String nome, String codigoServico) {
    }

    public ProdutoRef buscarProduto(UUID produtoId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri("/api/v1/produtos/{id}", produtoId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(ProdutoRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new BusinessException(String.format(Constants.PEDIDO_PRODUTO_NAO_ENCONTRADO, produtoId), HttpStatus.BAD_REQUEST);
        } catch (HttpServerErrorException e) {
            throw new BusinessException(Constants.CADASTRO_SERVICE_INDISPONIVEL, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    // P2P (spec/p2p-compras.md, Fase 2) — fornecedor ativo na emissão do pedido (RN-P2P-02).
    public FornecedorRef buscarFornecedor(UUID fornecedorId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri("/api/v1/fornecedores/{id}", fornecedorId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(FornecedorRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new BusinessException(Constants.FORNECEDORES_NOT_FOUND, HttpStatus.BAD_REQUEST);
        } catch (HttpServerErrorException e) {
            throw new BusinessException(Constants.CADASTRO_SERVICE_INDISPONIVEL, HttpStatus.SERVICE_UNAVAILABLE);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record FornecedorRef(UUID pessoaId, String pessoaNomeRazao, Boolean ativo) {
    }

    // P2P (spec/p2p-compras.md, Fase 4) — CNPJ do fornecedor pro payload nfe.entrada.aprovada
    // (Fin.md §F4.2). Best-effort: pessoa não encontrada não deve travar o faturamento do
    // recebimento, o evento simplesmente sai com fornecedorCnpj nulo.
    public PessoaRef buscarPessoa(UUID pessoaId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri("/api/v1/pessoas/{id}", pessoaId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(PessoaRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PessoaRef(String documento) {
    }

    // P2P (spec/p2p-compras.md, Fase 2) — preco_custo do ProdutoFornecedor em lote, pro alerta de
    // preço fora da faixa (RN-P2P-04). Best-effort: se o cadastro-service falhar ou o vínculo não
    // existir, o alerta simplesmente não dispara pro item — não bloqueia a emissão do pedido.
    public Map<UUID, BigDecimal> buscarPrecosCusto(List<UUID> produtoIds, UUID fornecedorId, Long tenantId, UUID userId) {
        if (produtoIds.isEmpty()) {
            return Map.of();
        }
        try {
            List<ProdutoFornecedorRef> vinculos = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/interno/produto-fornecedor")
                            .queryParam("produtoIds", produtoIds)
                            .queryParam("fornecedorId", fornecedorId)
                            .build())
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<ProdutoFornecedorRef>>() { });
            return vinculos == null ? Map.of() : vinculos.stream()
                    .filter(v -> v.precoCusto() != null)
                    .collect(Collectors.toMap(ProdutoFornecedorRef::produtoId, ProdutoFornecedorRef::precoCusto));
        } catch (Exception e) {
            log.warn("Falha ao buscar preço de custo no cadastro-service para fornecedorId={}: {}", fornecedorId, e.getMessage());
            return Map.of();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ProdutoFornecedorRef(UUID produtoId, BigDecimal precoCusto) {
    }

    // Emissão fiscal (faturamento → POST /emissao/documentos): emitente, destinatário e dados do produto pra nota,
    // já no formato do contrato da emissão. 4xx do cadastro (ex.: pessoa sem endereço) sobe como BusinessException.
    /** Emitente da nota: {@code estabelecimentoId}, senão o do {@code depositoId}, senão o próprio — a filial também emite. */
    public EmitenteEmissaoRef buscarEmitenteEmissao(Long tenantId, UUID userId, UUID estabelecimentoId, UUID depositoId) {
        return buscarParteEmissao(uriBuilder -> uriBuilder.path("/api/v1/interno/emissao/emitente")
                        .queryParamIfPresent("estabelecimentoId", Optional.ofNullable(estabelecimentoId))
                        .queryParamIfPresent("depositoId", Optional.ofNullable(depositoId)).build(),
                EmitenteEmissaoRef.class, tenantId, userId);
    }

    public DestinatarioEmissaoRef buscarDestinatarioEmissao(UUID pessoaId, Long tenantId, UUID userId) {
        return buscarParteEmissao(uriBuilder -> uriBuilder.path("/api/v1/interno/emissao/destinatario/{id}").build(pessoaId),
                DestinatarioEmissaoRef.class, tenantId, userId);
    }

    public ProdutoNotaRef buscarProdutoParaNota(UUID produtoId, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri("/api/v1/produtos/{id}", produtoId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(ProdutoNotaRef.class);
        } catch (HttpClientErrorException.NotFound e) {
            throw new BusinessException(String.format(Constants.PEDIDO_PRODUTO_NAO_ENCONTRADO, produtoId), HttpStatus.BAD_REQUEST);
        }
    }

    private <T> T buscarParteEmissao(Function<UriBuilder, URI> uri, Class<T> tipo, Long tenantId, UUID userId) {
        try {
            return restClient.get()
                    .uri(uri)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(tipo);
        } catch (HttpClientErrorException e) {
            throw new BusinessException(Constants.EMISSAO_DADOS_PARTE_INDISPONIVEIS, HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EnderecoEmissaoRef(String logradouro, String numero, String complemento, String bairro,
                                     String codigoMunicipio, String municipio, String uf, String cep) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EmitenteEmissaoRef(UUID emitenteId, String cnpj, String razaoSocial, String nomeFantasia,
                                     String inscricaoEstadual, String inscricaoMunicipal, String crt,
                                     EnderecoEmissaoRef endereco) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DestinatarioEmissaoRef(String documento, String nome, String indicadorIe, String inscricaoEstadual,
                                         EnderecoEmissaoRef endereco) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProdutoNotaRef(String sku, String nome, String unidade, String ncm, String origem,
                                 String codigoTributacaoNacional, String nbs, String classTrib, String cstIbsCbs, String csosn) {
    }

    private void headersInternos(HttpHeaders headers, Long tenantId, UUID userId) {
        headers.add(Constants.HEADER_INTERNAL_SECRET, internalSecret);
        headers.add(Constants.HEADER_TENANT_ID, String.valueOf(tenantId));
        headers.add(Constants.HEADER_USER_ID, userId.toString());
    }

    // Records locais só com os campos que este client usa — @JsonIgnoreProperties porque a
    // resposta real do cadastro-service traz outros campos (id, createdAt, _links etc).
    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ClienteRef(BigDecimal limiteCredito, UUID pessoaId) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ParcelasEnvelope(Embedded _embedded) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Embedded(List<ParcelaRef> parcelas) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record ParcelaRef(Integer numeroParcela, Integer diasPrazo, BigDecimal percentual, String formaPagamento) {
    }

    // Público: PedidoController usa o tipo do produto pra montar o item do pedido, e o nome pra
    // mensagem de erro de produto inativo (em vez do UUID cru, ilegível pro usuário).
    // finalidade [D6, §12] — REVENDA/USO_CONSUMO/MATERIA_PRIMA/PRODUTO_ACABADO, usado por EstoqueService
    // pra decidir bloqueio de saldo negativo por finalidade (RN-EST-12).
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record ProdutoRef(String tipo, String codigoServico, Boolean ativo, String ncm, String classTrib,
                              String nome, String finalidade) {
        // ponytail: overload preserva as chamadas existentes (O2C/P2P) que não usam finalidade.
        public ProdutoRef(String tipo, String codigoServico, Boolean ativo, String ncm, String classTrib, String nome) {
            this(tipo, codigoServico, ativo, ncm, classTrib, nome, null);
        }
    }

    // P2 (spec/modulos/o2c-vendas/o2c-vendas.md, gaps do D4) — UF/IBGE do cliente pro MotorFiscalRequest.
    public EnderecoFiscalRef buscarEnderecoFiscal(UUID pessoaId, Long tenantId, UUID userId) {
        try {
            EnderecoEnvelope envelope = restClient.get()
                    .uri("/api/v1/pessoas/{pessoaId}/enderecos", pessoaId)
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(EnderecoEnvelope.class);
            List<EnderecoRef> enderecos = envelope != null && envelope._embedded() != null
                    ? envelope._embedded().enderecos() : List.of();
            // ponytail: cadastro-service não tem endpoint dedicado de endereço fiscal — prioriza
            // tipo=FISCAL, senão o principal, senão o primeiro da lista. Sobe pra endpoint dedicado
            // (ou pro modelo de Estabelecimento, spec/estabelecimentos-filiais.md) se isso não bastar.
            return enderecos.stream()
                    .filter(e -> "FISCAL".equals(e.tipo()))
                    .findFirst()
                    .or(() -> enderecos.stream().filter(e -> Boolean.TRUE.equals(e.principal())).findFirst())
                    .or(() -> enderecos.stream().findFirst())
                    .map(e -> new EnderecoFiscalRef(e.uf(), e.ibgeCodigo()))
                    .orElse(null);
        } catch (HttpClientErrorException.NotFound e) {
            return null;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EnderecoEnvelope(EnderecoEmbedded _embedded) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EnderecoEmbedded(List<EnderecoRef> enderecos) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EnderecoRef(String tipo, String uf, String ibgeCodigo, Boolean principal) {
    }

    public record EnderecoFiscalRef(String uf, String ibgeCodigo) {
    }

    // Fase 6 (spec/estabelecimentos-filiais.md §6.1) — pessoaId do estabelecimento emitente do
    // tenant, usado pra buscar o endereço fiscal de origem (ufOrigem) no faturamento.
    public UUID buscarPessoaIdEstabelecimentoProprio(Long tenantId, UUID userId) {
        EstabelecimentoProprioRef proprio = buscarEstabelecimentoProprio(tenantId, userId);
        return proprio != null ? proprio.pessoaId() : null;
    }

    /** Estabelecimento emitente do tenant (pessoa dona + CRT); {@code null} se o tenant ainda não definiu um. */
    public EstabelecimentoProprioRef buscarEstabelecimentoProprio(Long tenantId, UUID userId) {
        return buscarEstabelecimentoEmitente(tenantId, userId, null, null);
    }

    /** Emitente do pedido: {@code estabelecimentoId}, senão o do {@code depositoId}, senão o próprio. */
    public EstabelecimentoProprioRef buscarEstabelecimentoEmitente(Long tenantId, UUID userId, UUID estabelecimentoId, UUID depositoId) {
        try {
            return restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/estabelecimentos/proprio")
                            .queryParamIfPresent("estabelecimentoId", Optional.ofNullable(estabelecimentoId))
                            .queryParamIfPresent("depositoId", Optional.ofNullable(depositoId)).build())
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(EstabelecimentoProprioRef.class);
        } catch (HttpClientErrorException e) {
            if (estabelecimentoId != null || depositoId != null) {
                // emitente escolhido (direto ou pelo depósito) inválido ou sem endereço: erro claro, nunca "sem estabelecimento"
                throw new BusinessException(Constants.ESTABELECIMENTO_EMITENTE_INVALIDO, HttpStatus.UNPROCESSABLE_ENTITY);
            }
            if (e instanceof HttpClientErrorException.NotFound) {
                return null;
            }
            throw e;
        }
    }

    /** {@code crt} é o nome do enum do cadastro (SIMPLES_NACIONAL, SIMPLES_EXCESSO, REGIME_NORMAL, MEI). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record EstabelecimentoProprioRef(UUID pessoaId, String crt, String uf) {
        public EstabelecimentoProprioRef(UUID pessoaId, String crt) {
            this(pessoaId, crt, null);
        }
    }

    // E6 (spec/modulos/estoque/estoque.md §5.1) — estoqueMinimo em lote pro badge "abaixo do mínimo" do GET
    // /estoque/saldos. Best-effort: se o cadastro-service falhar, loga warn e devolve vazio — o
    // badge simplesmente não aparece, não trava a consulta de saldos.
    public Map<UUID, BigDecimal> buscarEstoqueConfig(List<UUID> produtoIds, UUID depositoId, Long tenantId, UUID userId) {
        if (produtoIds.isEmpty()) {
            return Map.of();
        }
        try {
            List<EstoqueConfigRef> configs = restClient.get()
                    .uri(uriBuilder -> uriBuilder.path("/api/v1/interno/estoque-config")
                            .queryParam("produtoIds", produtoIds)
                            .queryParam("depositoId", depositoId)
                            .build())
                    .headers(headers -> headersInternos(headers, tenantId, userId))
                    .retrieve()
                    .body(new ParameterizedTypeReference<List<EstoqueConfigRef>>() { });
            return configs == null ? Map.of() : configs.stream()
                    .collect(Collectors.toMap(EstoqueConfigRef::produtoId, EstoqueConfigRef::estoqueMinimo));
        } catch (Exception e) {
            log.warn("Falha ao buscar estoqueMinimo no cadastro-service para depositoId={}: {}", depositoId, e.getMessage());
            return Map.of();
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EstoqueConfigRef(UUID produtoId, BigDecimal estoqueMinimo) {
    }
}
