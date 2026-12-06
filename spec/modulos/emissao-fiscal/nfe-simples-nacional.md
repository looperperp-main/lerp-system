# NF-e para emitente do Simples Nacional — plano

> Última atualização: 6 de dezembro de 2026
> Status: **Fatias 1, 2, 3 (parcial) e 4 (parcial) ESCRITAS em 30/11/2026, NÃO TESTADAS** (ver §9). Plano escrito ao fim da sessão de teste de homologação da Noma (tenant 27).
> Branch: `feat-emissao`. Regra do projeto: o Claude não roda build/testes; tudo abaixo é "não testado" até o usuário rodar.

## 1. Por que existe

A Noma Studio (CNPJ 69.443.536/0001-88) é **Simples Nacional desde 02/10/2026**, não é MEI e **não é optante do
regime regular de IBS/CBS** (consulta de optantes da Receita, 30/11/2026). Hoje o emissor só emite NF-e de regime
normal:

- `DocumentoFiscalGuardaService.validarEmitente` (linhas ~70-75) recusa qualquer CRT ≠ 3 com
  `EMISSAO_ERRO_CRT_NAO_SUPORTADO`.
- `NfeXml`/`NfeXmlBuilder` só geram `ICMS00/20/40` (CST), PIS/COFINS com valor e `IBSCBS`/`IBSCBSTot`.
- Por isso o estabelecimento da Noma está com CRT 3: é o valor **provisório** com que a matriz nasce
  (`EstabelecimentoService.java:138-142`, `REGIME_NORMAL`), e foi o único que a NF-e aceitava. Não é o regime real.

As NF-e de homologação desta sessão (ICMS 18%, PIS/COFINS destacados) provam o pipeline (montagem, assinatura,
transmissão, schema), **não** como a Noma deve emitir.

## 2. Premissa de desenho: regime é setup, não código

O CRT já é dado de cadastro: `Estabelecimento.crt` (enum `CodigoRegimeTributario`: `SIMPLES_NACIONAL(1)`,
`SIMPLES_EXCESSO(2)`, `REGIME_NORMAL(3)`, `MEI(4)`), `@NotNull` no `EstabelecimentoRequestDTO`, editável em
`estabelecimento-form`. Chega ao emissor em `EmitenteDTO.crt`. **O plano não cria config nova de regime**: o
emissor passa a *obedecer* o CRT que já vem, em vez de recusar. O usuário corrige o regime da Noma no formulário
de estabelecimento (CRT 3 → 1) — passo de setup, sem código.

## 3. O que a NF-e de Simples Nacional exige (a confirmar com o contador, §6)

| Grupo | Regime normal (hoje) | Simples Nacional (CRT 1) |
|---|---|---|
| `emit/CRT` | 3 | 1 (2 = excesso de sublimite) |
| ICMS | `ICMS00/20/40` por CST | `ICMSSN101/102/103/201/202/203/300/400/500/900` por **CSOSN** |
| PIS / COFINS | `PISAliq`... com valor | `PISOutr`/`PISNT` com CST 49/99 (ou 07/08), valor zero |
| IPI | não sai | não sai (salvo indústria; a Noma fabrica luminárias — ver §6) |
| IBS/CBS (`IBSCBS`, `IBSCBSTot`) | destacado | **omitido** se o emitente não é do regime regular (confirmar, §6) |
| CFOP | `5102`... | igual (CFOP não muda com o regime) |

Notas: CSOSN 102 (sem permissão de crédito) é o caso comum de venda a consumidor/não contribuinte;
500 = ICMS já cobrado por ST; 101 = com permissão de crédito (art. 23 da LC 123; exige alíquota e valor do crédito).

## 4. Achados do código (verificados em 30/11/2026)

1. **Guarda recusa CRT ≠ 3** — `DocumentoFiscalGuardaService.validarEmitente`.
2. **Sem CSOSN em lugar nenhum**: `SnapshotFiscalItemDTO` tem `cstIcms` `@NotBlank` e `cstPis`/`cstCofins`; não há
   campo de CSOSN. `NfeXml` não tem `ICMSSN*`.
3. **`FiscalServiceClient` fixa `regimeEmpresa = Constants.REGIME_LUCRO_PRESUMIDO`** (linha ~71; o comentário
   `ponytail:` das linhas 30-31 admite que o regime real do estabelecimento não é lido). O motor, portanto, nunca
   viu o regime da Noma. O `fiscal-service` já tem o conceito (`regimeEmpresa`, `regimeAplicado`), mas não resolve
   CSOSN.
4. **PIS/COFINS são provisórios**: `Constants.EMISSAO_*_PIS_COFINS_PROVISORIO` (CST 01, 0,65%/3,00%) montados em
   `EmissaoFaturamentoService` (~linhas 265-272). Em Simples não há valor a destacar; as constantes só valem para
   regime normal, e o comentário do `Constants` diz "não cumulativo" enquanto os números são do cumulativo
   (inconsistente).
5. **O padrão de ramificar por CRT já existe para NFS-e**: `EmissaoFaturamentoService` distingue
   `EMISSAO_CRT_SIMPLES_NACIONAL` (~linhas 142-144). Falta o equivalente para NF-e.
6. **IBS/CBS no cadastro do produto**: `cst_ibs_cbs` e `cClassTrib` passaram a ser obrigatórios na mercadoria
   nesta sessão. Para Simples fora do regime regular esses campos deixam de fazer sentido na NF-e — decidir em §6.

## 5. Fatias propostas

**Fatia 0 — Setup (sem código).** Usuário muda o CRT da Noma para 1 no `estabelecimento-form`. Confirmar com o
contador: CSOSN a usar, se há ST, e se a Noma é indústria (IPI).

**Fatia 1 — Emissor aceita CRT 1/2 (`emissao-fiscal-service`).**
- `DocumentoFiscalGuardaService.validarEmitente`: aceitar `1` (e `2`); manter recusa de `4` (MEI) e de valores
  desconhecidos. Constantes novas/ajustadas em `Constants.java`.
- Guarda de item: para CRT 1/2 exigir `csosn` (não `cstIcms`); manter a validação de CST para CRT 3.
  `SnapshotFiscalItemDTO` ganha `csosn` opcional; `cstIcms` deixa de ser `@NotBlank` (validação condicional no
  guarda, pelo CRT).
- Guarda de PIS/COFINS: para Simples não exigir base/alíquota (hoje `exigirBaseEAliquota`).
- Guarda de IBS/CBS: para emitente fora do regime regular, não exigir `cstIbsCbs`/`cClassTrib`.

**Fatia 2 — XML (`NfeXml` + `NfeXmlBuilder`).**
- Records `IcmsSn*` (começar só pelos que a Noma usa: 102, 500, 101). `orig` + `CSOSN` (+ campos próprios de cada
  grupo).
- `PISOutr`/`PISNT` e `COFINSOutr`/`COFINSNT` para Simples.
- `IBSCBS` por item e `IBSCBSTot` condicionais: omitir quando o emitente não é do regime regular.
- `ICMSTot` continua obrigatório; conferir `vNF`.
- Testes no `NfeXmlBuilderTest` contra o XSD (`/xsd/nfe/nfe_v4.00.xsd`) para cada grupo novo, com CRT 1.

**Fatia 3 — Origem dos dados (`operacoes-service` + `fiscal-service`).**
- `FiscalServiceClient`: parar de fixar `LUCRO_PRESUMIDO`; mapear o CRT do estabelecimento para o `regimeEmpresa`
  do motor (criar a constante em `Constants.REGIME_*` se não existir).
- `EmissaoFaturamentoService.montarItem`: ramificar por CRT. Simples → monta `csosn`, PIS/COFINS sem valor, sem
  IBS/CBS. Normal → fluxo atual.
- Restringir as constantes `*_PROVISORIO` de PIS/COFINS ao regime normal e corrigir o comentário.

**Fatia 4 — Cadastro (`cadastro-service` + front).**
- Decidir onde mora o CSOSN (§6). Se no produto: coluna `csosn varchar(3)` (migration `cadastro-schema-020`),
  campo no `ProdutoService.validarTipo` e no `produtos-form`. Revisar a obrigatoriedade de `cst_ibs_cbs` e
  `cClassTrib` feita nesta sessão para não bloquear tenants Simples.
- Revisar `ProdutoServiceTest` e `EmissaoFaturamentoServiceTest` na mesma mudança (regra do projeto).

**Fatia 5 — Homologação real.** Mudar o CRT da Noma para 1, ajustar o produto, faturar, conferir
`emissao.documento_fiscal` (`status`, `ambiente`, `protocolo`, `ultima_mensagem_sefaz`) e a consulta pública da chave.

## 6. Decisões em aberto (precisam do contador / do usuário)

1. **Qual CSOSN** a Noma usa em venda normal (102?), se há venda com ST (500), e se aproveita crédito (101).
2. **Noma é indústria** (CNAE 2740-6/02, fabricação de luminárias): pode haver IPI e CFOP `5101` (venda de produção
   própria) em vez de `5102`. Hoje o CFOP vem do motor/matriz; conferir.
3. **Onde mora o CSOSN**: no produto (como o CST de IBS/CBS) ou derivado por regra do motor (tabela por regime e
   operação). Recomendação: começar no produto (simples, explícito), migrar para o motor depois.
4. **IBS/CBS para Simples**: confirmar que a NF-e de emitente fora do regime regular realmente não leva
   `IBSCBS`/`IBSCBSTot` em 2026 (NT 2025.002 e atualizações) e, se leva, com que CST.
5. **Sublimite (CRT 2)**: tratar junto ou deixar recusado até haver cliente nessa situação.

## 7. Fora de escopo

- MEI (CRT 4): não emite NF-e de mercadoria por este fluxo; continua recusado.
- NFS-e: já suporta Simples Nacional (CRT 1), não muda.
- PIS/COFINS reais para regime normal no `fiscal-service` (item 7.9 do motor): trabalho separado.

## 9. Implementado em 30/11/2026 (nada rodado via `mvn`/`ng`)

- **Fatia 1:** `DocumentoFiscalGuardaService` aceita CRT 1 (2 e 4 seguem recusados); para CRT 1 exige `csosn` ∈
  {102,103,300,400,500} e não exige CST de ICMS/IBS/CBS nem base/alíquota de PIS/COFINS; IPI/FCP/DIFAL informados
  continuam bloqueando. Para CRT 3, `cstIcms`/`cstIbsCbs`/`cClassTrib` em branco viram 400 na guarda
  (saíram do `@NotBlank` do `SnapshotFiscalItemDTO`, que ganhou `csosn` no fim).
- **Fatia 2:** `NfeXml.IcmsSn` (`ICMSSN102`, `ICMSSN500`); `NfeXmlBuilder` monta ICMS por CSOSN, omite `IBSCBS` e
  `IBSCBSTot` no CRT 1. PIS/COFINS CST 49 zerado cai no `PISOutr`/`COFINSOutr` já existente. Teste de XSD com os 5 CSOSN.
- **Fatia 3 (parcial):** `EmissaoFaturamentoService.montarItem` ramifica por CRT (`montarItemSimples`: CSOSN do
  produto, PIS/COFINS 49 zerado, sem IBS/CBS). **Falta** o `FiscalServiceClient` ainda fixar `LUCRO_PRESUMIDO` no
  motor (o emissor ignora ICMS/IBS do motor no CRT 1, então não bloqueia a NF-e) e restringir as constantes `*_PROVISORIO`.
- **Fatia 4 (parcial):** `produto.csosn` (migration `cadastro-schema-020`, `cad-058`), DTOs, validação de formato no
  `ProdutoService`, campo no `produtos-form`. **Falta** revisar a obrigatoriedade de `cst_ibs_cbs`/`classTrib` no
  `ProdutoService.validarTipo`: ainda bloqueia o cadastro de produto em tenant Simples.
- **Fatia 4 (fechada, NÃO testada):** `ProdutoService.validarTipo(produto, tenantId)` lê o CRT do estabelecimento
  **próprio** do tenant (`proprio=true`, o mesmo que o emissor usa; só um por tenant, índice único parcial, então
  filiais com CRT diferente não influenciam; sem estabelecimento próprio cai no regime normal). Mercadoria + SIMPLES_NACIONAL:
  exige `origem` e `csosn` (3 dígitos), `classTrib`/`cstIbsCbs` opcionais (CST, se vier, segue com 3 dígitos). Serviço (NFS-e) e
  regime normal inalterados. `GET /estabelecimentos/proprio` passou a devolver `{pessoaId, crt}`; `produtos-form` busca o
  regime e troca validadores/asteriscos/hint (falha na consulta ⇒ regras do regime normal; o backend é a validação final).
  Testes: `ProdutoServiceTest` (+5), `EstabelecimentoProprioControllerTest`, `produtos-form.spec.ts` (reescrito com providers HTTP).
  O backend aceita qualquer CSOSN de 3 dígitos; o emissor continua barrando fora de {102,103,300,400,500}.
- **Fatia 3 / `FiscalServiceClient` (fechada, NÃO testada):** `calcularItem(..., ufOrigem, crt)` deixou de fixar
  `LUCRO_PRESUMIDO`; `regimeDoMotor(crt)` mapeia o CRT do estabelecimento próprio (lido por
  `CadastroServiceClient.buscarEstabelecimentoProprio`, mesmo GET que já dava a `ufOrigem`): SIMPLES_NACIONAL e MEI
  passam com o mesmo nome (já existem em `Constants.REGIME_*`, sem constante nova), REGIME_NORMAL, SIMPLES_EXCESSO e CRT
  ausente caem em LUCRO_PRESUMIDO (o CRT não distingue Presumido de Real). O `fiscal-service` já trata
  `SIMPLES_NACIONAL` (CSOSN no lugar de CST de ICMS, alíquota CBS seedada em `fiscal-schema-002/007`) e `MEI` (devolve
  zerado). Atenção: o snapshot passa a guardar o resultado do motor para Simples (CSOSN do motor, IBS/CBS conforme
  regime), mas o emissor continua ignorando ICMS/IBS do motor no CRT 1. Testes: `FiscalServiceClientTest` (+2),
  `PedidoServiceTest` (stub com 7 argumentos).
- **Constantes PIS/COFINS provisórias (SUPERADO em 6 de dezembro de 2026: as constantes `*_PROVISORIA` foram
  removidas e o regime normal usa o PIS/COFINS do motor via snapshot; ver `spec/fiscal/pis-cofins-difal-calculo.md`;
  texto abaixo é histórico) (fechada, NÃO testada):** conferidas contra a regra em
  `spec/fiscal/pis-cofins-difal-calculo.md` §4.1: Lucro Presumido = cumulativo, 0,65%/3,00%, CST 01 (vale para os dois
  regimes), então **os números estavam certos e não há inconsistência** (o comentário antigo "não cumulativo" é que
  errava; corrigido). Restrição ao regime normal já existia (ramo Simples retorna antes; CRT 2/4 recusados). Correção
  real: a base de PIS/COFINS agora é `valorTotal − valorIcms` (ICMS destacado excluído, STF Tema 69), como a spec
  manda; antes usava o valor cheio. Lucro Real (1,65%/7,60%) segue fora de escopo. Sem teste novo para o regime normal
  (o `EmissaoFaturamentoServiceTest` só cobre PIS/COFINS no Simples).
- **Status da emissão visível no pedido (escrita, NÃO testada):** a API do pedido NÃO devolvia os campos de emissão
  (só o banco). `PedidoResponseDTO` ganhou `documentoFiscalId/statusEmissao/mensagemEmissao` e o trio `...Nfse` (o
  MapStruct mapeia por nome). `DocumentoFiscalResponseDTO` ganhou `protocolo` e `ultimaMensagemSefaz` (motivo da
  rejeição; `mensagem` só vem preenchida em ERRO). O front consulta `GET /emissao/documentos/{id}` (gateway
  `/emissao/**`, escopo de tenant no service) e o `pedido-detalhe` mostra o painel "Nota fiscal" (uma linha por NF-e/NFS-e):
  status do documento, número/série, protocolo, chave, mensagem de falha; estados de consulta em andamento, erro de
  consulta e FALHA_ENVIO tratados. Sem testes novos (nem `PedidoControllerTest` nem o spec do detalhe cobrem isso).
  **Pendência registrada, não implementada:** pedido em `FALHA_ENVIO` não tem reenvio; o painel só mostra a falha.
  Observação: o painel mostra o estado na hora de abrir a página; documento ainda em TRANSMITIDO exige recarregar.
- **Sem implementar:** CSOSN 101/201/202/203/900 e CRT 2 (decisões §6.1 e §6.5).

## 8. Contexto da sessão de origem (para quem retomar)

- Rejeições superadas em homologação: 225 (schema: `xFant`/`xCpl` vazios → `vazioParaNulo` no `NfeXmlBuilder`) e
  434 (`indIntermed` obrigatório com `indPres` 2/3/4/9 → fixo `0`, `Constants.NFE_SEM_INTERMEDIADOR`). Os testes
  foram rodados pelo usuário (confirmado por ele em 30/11/2026).
- **Nota 4 AUTORIZADA em HOMOLOGACAO**, conferido no banco: `status = AUTORIZADO`, `protocolo = 131260154265050`,
  `100 - Autorizado o uso da NF-e`. Notas 1 e 2: 225; nota 3: 434. Totais (ICMS 90,00; PIS 3,25; COFINS 15,00;
  IBS 0,50; CBS 4,50 sobre base 500,00) batem com as alíquotas usadas.
- **Notas 5, 6, 7 e 8 também AUTORIZADAS em HOMOLOGACAO** (informado pelo usuário em 6 de dezembro de 2026; todas
  pela matriz, o único emitente testado até aqui). Protocolos **não conferidos no banco** nesta atualização:
  registrar aqui ao consultar `documento_fiscal` (`protocolo`, `status`). Segue sem teste real: a filial (janeiro de
  2027) e qualquer CSOSN além do 102.
