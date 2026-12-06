# Notas tomadas (documentos fiscais recebidos) — Fase 2

> Última atualização: 6 de dezembro de 2026

Status: **spec inicial, nada implementado.** Fase 2 deliberada, fora do MVP de emissão
(`emissao-fiscal.md` §6). Issue de backlog: #99. O desenho completo ainda será discutido —
as seções marcadas **[a discutir]** são esboço, não decisão.

## 1. Escopo

"Nota tomada" = documento fiscal em que o tenant é o **destinatário/tomador**:

| Documento | Como chega | Fatia |
|---|---|---|
| NF-e de fornecedor | `NFeDistribuicaoDFe` (SEFAZ), por NSU incremental | 2.1 |
| Manifestação do destinatário | `RecepcaoEvento` (210200/210210/210220/210240) | 2.2 |
| NFS-e tomada | consulta de documentos recebidos no ADN | 2.4 [a discutir] |
| CT-e tomado | distribuição DF-e de CT-e | fora desta fase |

Hoje o XML de entrada **não existe em lugar nenhum**: `RecebimentoMercadoria`
(`operacoes-service`) guarda só número/série/chave/data digitados à mão
(`RecebimentoMercadoria.java:79-99`).

## 2. Onde mora

**`emissao-fiscal-service`**, pacote próprio (`services/dfe`, domínio `NotaRecebida`),
porque reaproveita certificado A1 por emitente, SOAP com mTLS, `EndpointResolverService`,
idempotência, outbox Kafka, jobs agendados e a guarda de XML (`direcao=ENTRADA`, decisão de
22/09/2026). Regras do serviço mantidas: nome neutro (`emitenteId`), nunca conceitos do
erp-vsd (Estabelecimento/Pessoa).

## 3. Fluxo

1. **Job de consulta** por emitente com certificado ativo: chama `NFeDistribuicaoDFe` com o
   `ultNSU` persistido; o NSU só avança depois de gravar o lote (reentrância segura).
   Respeita `cStat 137` (sem documentos) e `656` (consumo indevido): nunca consultar de novo
   antes do prazo que a SEFAZ manda (~1h) — backoff por emitente.
2. Cada `docZip` é descompactado (gzip+base64; já existe `GzipBase64` do ADN) e vira
   `NotaRecebida`: resumo (`resNFe`) ou XML completo (`procNFe`). Chave única por
   (emitente, chave de acesso) — idempotente.
3. XML completo é gravado na guarda com `direcao=ENTRADA`.
4. Evento Kafka `nota.recebida` avisa o `operacoes-service`; a tela "Notas recebidas" lista
   as pendentes de manifestação.
5. **Manifestação** (ciência, confirmação, desconhecimento, não realizada) é assíncrona,
   como toda integração SEFAZ do projeto: `202` + id, desfecho por evento e `GET .../{id}`;
   após timeout, consultar antes de reenviar. Sem **ciência** a SEFAZ só entrega o resumo —
   o XML completo exige manifestar primeiro.
6. No P2P, o recebimento passa a aceitar "importar de nota recebida": preenche `nfe_*` e os
   itens em vez da digitação manual (já previsto em `p2p-compras.md:548`).

## 4. Relação com contas a pagar [a discutir — só o início]

O contrato existente é a ponta **P2P → financeiro**: `POST /recebimentos/{id}/faturar`
publica `nfe.entrada.aprovada` (payload do Fin.md §F4.2) e o `financeiro-service` — que
**ainda não existe** — criará os títulos com `origem = 'NF_ENTRADA'` e
`origem_documento_id = nfe_chave` (`p2p-compras.md`, "Integração com o financeiro").

A nota tomada entra **antes** desse ponto, sem criar um segundo caminho para o AP:

```
SEFAZ ─DistDFe→ NotaRecebida ─(escolhida no recebimento)→ RecebimentoMercadoria
      → faturar → nfe.entrada.aprovada → financeiro-service → título a pagar
```

Pontos já visíveis:

- **Chave de acesso = elo.** `nfe_chave` do recebimento passa a vir da `NotaRecebida`;
  título e nota ficam ligados por `origem_documento_id`.
- **Dados reais no lugar dos digitados:** valor total, data de emissão e CNPJ do emitente
  vêm do XML, reduzindo divergência entre nota e título. As `parcelas` seguem calculadas
  pela condição de pagamento; a duplicata do XML (`cobr/dup`), quando existir, vira
  sugestão/validação das parcelas, não substituta [a discutir].
- **`impostos`** hoje zerados no evento (decisão do MVP do P2P); com o XML os valores
  podem ser preenchidos de verdade [a discutir].
- **Nota sem recebimento** (serviço, despesa sem estoque): precisa de caminho próprio para
  gerar título sem pedido de compra [a discutir].
- **Manifestação × pagamento:** desconhecer a operação deve impedir ou alertar a geração de
  título para a nota [a discutir].
- **Duplicidade:** a mesma chave não pode gerar dois títulos — `nfe_chave` já é única por
  tenant no recebimento; manter.

Nada disso é implementável antes de existir o `financeiro-service`; até lá vale só o
contrato do evento.

## 5. Pré-requisitos e riscos

- Certificado A1 com o CNPJ do destinatário. **Matriz:** já existe. **Filial:** só no teste
  real de janeiro/2027 (CNPJ completo da filial).
- `NFeDistribuicaoDFe` não tem homologação útil (a SEFAZ entrega poucos documentos de
  teste) — validar com a matriz em produção.
- Limite de consumo da SEFAZ (`cStat 656`) é o principal risco operacional: retry cego
  bloqueia o CNPJ por 1h ou mais.
- Guarda de 5 anos dos XMLs de entrada (mesmo arquivo frio do XML emitido).

## 6. Fatias propostas

| Fatia | Entrega |
|---|---|
| 2.1 | Domínio `NotaRecebida` + cursor de NSU + job de consulta + guarda do XML |
| 2.2 | Manifestação do destinatário (assíncrona) |
| 2.3 | Tela "Notas recebidas" + importação no recebimento do P2P |
| 2.4 | NFS-e tomada (ADN) [a discutir] |
| 2.5 | Ligação com contas a pagar (depende do `financeiro-service`) |

## 7. Pontos em aberto

1. O "desenho próprio" da Fase 2 citado em `emissao-fiscal.md` §6 — confrontar com este
   esboço.
2. Manifestação automática de ciência ou sempre manual?
3. Nota sem recebimento → título (§4).
4. Duplicata do XML: sugestão ou fonte das parcelas?
