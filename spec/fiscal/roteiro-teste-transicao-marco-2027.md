# Roteiro de teste: transição de janeiro a março de 2027

**Última atualização:** 28 de dezembro de 2026

**Implementado em 28/12/2026 (CBS 10,4, PIS/COFINS até 28/02, IS a partir de 01/03), NÃO testado.** P1 adotada como IS = 0 e fora da base até 28/02; P2 a P7 seguem abertas. Os requisitos vêm de notícia de dezembro de 2026 confirmada em fontes secundárias (conferir no texto oficial antes de produção).

## Requisitos

- **R1:** cobrança de CBS, das novas alíquotas do IBS e do IS começa em 01/03/2027.
- **R2:** PIS/Cofins, IPI e IOF-Seguros seguem até 28/02/2027. Simples fora do regime regular também começa em março.
- **R3:** de 01/01 a 28/02, CBS e IBS destacados em teste, sem cobrança: CBS 10,4% e IBS 0,05% + 0,05%, com redutores.
- **R4:** até 28/02 o XML aceita alíquotas de 2026 e de 2027; o vTotDFe de BP-e, CT-e, NF3e, NFAg, NFCom e NFGas não soma IBS/CBS.
- **R5:** CBS de referência 2027 = 10,5%, menos 0,1 p.p. = 10,4% (Res. SF 61/2026, só 2027).

**Fora do motor:** IPI e IOF-Seguros não são calculados. BP-e, CT-e, NF3e, NFAg, NFCom e NFGas não são emitidos pelo ERP, então o vTotDFe de R4 não tem caso.

## Massa de dados

Salvo indicação: `cfop` 5101, `ncm` 84713012 (regime PADRAO), `ufOrigem`/`ufDestino` SP, `ibgeDestino` 3550308, `valorOperacao` 10.000,00, `LUCRO_REAL`, split desligado, `fiscal.base-ibs-cbs.excluir-tributos-legado=false`. ICMS legado: 1.800,00. "IBS" = estadual + municipal.

Tipos: **U** unitário (`MotorFiscalServiceTest`), **I** integração (SQL, HTTP ou entre serviços), **M** migração Liquibase.

## 1. Fronteiras de data

| # | Tipo | Entrada | Esperado |
|---|---|---|---|
| 1 | U | 31/12/2026, `LUCRO_PRESUMIDO` | CBS 90,00 (0,9%); IBS 10,00 (10,00 + 0,00); PIS 53,30 e COFINS 246,00 sobre 8.200,00 |
| 2 | U | 01/01/2027, `LUCRO_PRESUMIDO` | CBS 1.040,00; IBS 10,00 (5,00 + 5,00); **PIS 53,30 e COFINS 246,00**, CST 01, base 8.200,00; `percentualCbs` 10,4 |
| 3 | U | 28/02/2027, `LUCRO_PRESUMIDO` | igual ao caso 2 |
| 4 | U | 01/03/2027, `LUCRO_PRESUMIDO` | CBS 1.040,00; IBS 10,00; PIS, COFINS, CST e base PIS/COFINS nulos |
| 5 | U | 31/12/2027, `LUCRO_PRESUMIDO` | igual ao caso 4 |
| 6 | U | 15/02/2027, `LUCRO_REAL` | CBS 1.040,00; IBS 10,00; PIS/COFINS nulos; memória com `FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA` |
| 7 | U | 01/03/2027, `LUCRO_REAL` | mesmos valores, **sem** o aviso |
| 8 | U | 15/02/2027, `LUCRO_PRESUMIDO`, `pisCofinsRegimeEspecial=true` | PIS/COFINS nulos; `FISCAL_AVISO_PIS_COFINS_REGIME_ESPECIAL` |
| 9 | U | 15/01/2027, `LUCRO_PRESUMIDO`, flag de exclusão **ligada** | base 7.900,70; CBS 821,67; IBS 7,90 (3,95 + 3,95) |
| 10 | U | 15/03/2028 | **pendente P3.** Com 10,4: CBS 1.040,00; se mantido 8,4: 840,00. IBS 10,00; sem PIS/COFINS |
| 11 | U | 15/03/2029 | **pendente P3.** Hoje: CBS 850,00; IBS 185,00 (160,00 + 25,00); ICMS 1.620,00. IBS e ICMS não mudam |

## 2. Redutores (15/02/2027 e repetir em 01/03/2027: mesmos valores de IBS/CBS)

| # | Tipo | Entrada | CBS | IBS |
|---|---|---|---|---|
| 12 | U | `ncm` 10063021 (alíquota zero) | 0,00; `percentualCbs` 0 | 0,00 |
| 13 | U | `ncm` 21069090 (60%) | 416,00 (4,16%) | 4,00 (2,00 + 2,00) |
| 14 | U | `ncm` 21069090 + `cClassTrib` 200001 (zero vence o NCM) | 0,00 | 0,00 |
| 15 | U | serviço com redutor 30% (`cClassTrib` 200052, item admitido no Anexo VIII) | 728,00 | 7,00 (3,50 + 3,50) |
| 16 | U | serviço com redutor 40% (200048) | 624,00 | 6,00 |
| 17 | U | serviço com redutor 50% (200046) | 520,00 | 5,00 |
| 18 | U | serviço com redutor 70% (200027) | 312,00 | 3,00 |
| 19 | U | PROUNI (item 08.01, 200025) | 0,00 | 10,00 |
| 20 | U | Serviço financeiro (item 15.01, 010002), total absoluto 10,85% | **pendente P5.** Se mantido: 1.074,67 | 10,34 (5,17 + 5,17) |

Casos 15 a 18 exigem novas entradas em `TabelaFiscalFake`.

## 3. Produto, serviço, IS, entrada e regimes

| # | Tipo | Entrada | Esperado |
|---|---|---|---|
| 21 | U | `cfop` 5933, `codigoServico` 4.01, `cClassTrib` 200029, 1.000,00, 15/02/2027, `LUCRO_PRESUMIDO` | CBS 41,60; IBS 0,40; ISS 50,00; PIS 6,50; COFINS 30,00 |
| 22 | U | caso 21 em 01/03/2027 | CBS 41,60; IBS 0,40; ISS 50,00; sem PIS/COFINS |
| 23 | U | `cfop` 5933, item 1.01, `cClassTrib` 000001, 10.000,00, 01/01/2027 | CBS 1.040,00; IBS 10,00; ISS 500,00 |
| 24 | U | `ncm` 24022000 (IS 150% do seed), 01/03/2027 | IS 15.000,00; base 25.000,00; CBS 2.600,00; IBS 25,00; ICMS 1.800,00 |
| 25 | U | caso 24 em 15/02/2027 | **pendente P1.** IS não é cobrado. Se IS = 0: base 10.000,00, CBS 1.040,00, IBS 10,00 |
| 26 | U | `cfop` 1102 (entrada), 15/02/2027 | **pendente P6.** Se houver crédito: CBS 1.040,00; IBS 10,00 |
| 27 | U | `MEI`, 15/02/2027 e 01/03/2027 | IBS/CBS/IS 0,00, sem PIS/COFINS |
| 28 | U | `SIMPLES_NACIONAL`, 15/02/2027 e 01/03/2027 | **pendente P4.** Com destaque a 10,4: CBS 1.040,00, IBS 10,00, `csosn` 102 |
| 29 | U | split ligado, `splitPaymentAplicavel=true`, 15/02/2027 | **pendente P2.** Sem cobrança, o esperado provável é `valorSplitIbs`/`Cbs` = 0,00 |
| 30 | U | caso 29 em 01/03/2027 | `valorSplitCbs` 1.040,00; `valorSplitIbs` 10,00 |

## 4. Banco, API e serviços consumidores

| # | Tipo | Entrada | Esperado |
|---|---|---|---|
| 31 | M | changesets novos (após o `fiscal-053`, sem editar os aplicados) em base limpa e em base já no 053; consultar `aliq_cbs_regime` | 2027 = 10,4000 para `LUCRO_REAL` e `LUCRO_PRESUMIDO` (`SIMPLES_NACIONAL`: P4); 2026 = 0,9000; 2028+: P3 |
| 32 | M | mesma base, `aliq_ibs_municipio` | `0000000`: 2026 = 0,1/0,0; 2027 = 0,05/0,05; nenhuma linha nova por município |
| 33 | M | rollback dos changesets novos e reaplicação | 2027 volta a 8,4000 e depois 10,4000; boot com `ddl-auto=validate` sem erro |
| 34 | I | `TabelaFiscalJdbc` + `MotorFiscalService` sobre o schema novo, datas 28/02 e 01/03/2027 | PIS/COFINS só na primeira. Vale para qualquer modelagem da vigência (hoje `transicao_ano` é por ano) |
| 35 | I | `POST /fiscal/calcular` real com o caso 2 | 200, valores do caso 2, `percentualCbs` 10.4 |
| 36 | I | faturar pedido (10.000,00, `LUCRO_PRESUMIDO`) em 15/02/2027 e emitir NF-e | emissão não devolve 422 por falta de PIS/COFINS; XML com `pCBS` 10,4, `vPIS` 53,30, `vCOFINS` 246,00; `vNF` sem IBS/CBS |
| 37 | I | mesmo pedido, `valorTotalNf` e parcelas | 15/02: **pendente P2** (sem cobrança, o provável é 10.000,00; hoje o código soma e daria 11.050,00). 01/03: 11.050,00 |
| 38 | I | reenvio em 15/02/2027 de nota com snapshot sem PIS/COFINS, regime normal Presumido | recalcula, grava versão nova com PIS/COFINS e emite |
| 39 | I | mesmo reenvio em 01/03/2027 para pedido faturado em 28/02 | **pendente P7:** hoje usa a data do dia e acabaria em 422 |
| 40 | U | `NfeXmlBuilder` com snapshot de alíquotas 2026 (0,9/0,1) e outro com 2027 (10,4/0,05/0,05), emissão em 15/02/2027 | ambos geram XML, sem rejeição local e sem reescrever alíquota |

Para os casos 36 a 39, fixar o relógio: o faturamento usa `LocalDate.now()`.

## 5. Testes existentes que passam a contradizer

| Local | Problema |
|---|---|
| `fiscal-service/src/test/java/com/l/erp/fiscalservice/services/fiscal/TabelaFiscalFake.java:96` | 2027 inteiro com `pisCofinsVigente=false`; contradiz R2 |
| `fiscal-service/src/test/java/com/l/erp/fiscalservice/services/fiscal/TabelaFiscalFake.java:150` (e comentário nas linhas 76-77) | CBS 2027 = 8,40; contradiz R3/R5. Nenhum assert depende do valor, então não fica vermelho sozinho |
| `fiscal-service/src/test/java/com/l/erp/fiscalservice/services/fiscal/TabelaFiscalJdbcTest.java:206` e `:451-461` | afirmam que PIS/COFINS só valem em 2026 |
| `fiscal-service/src/test/java/com/l/erp/fiscalservice/services/fiscal/TabelaFiscalJdbcTest.java:251` e `:629` | só se P5 mudar o 10,85 |

Continuam válidos: `MotorFiscalServiceTest.java:835` (usa 15/03/2027) e os casos de 2026. O 880,00 de `MotorFiscalControllerTest` é valor de mock.

## Perguntas em aberto

- **P1:** IS entre 01/01 e 28/02: zero, ou destacado sem cobrança? Entra na base de IBS/CBS? (O seed de 150% começa em 01/01/2027.)
- **P2:** como "sem cobrança" aparece no sistema: indicador no retorno do motor, split zerado, IBS/CBS fora de `valorTotalNf` e das parcelas?
- **P3:** CBS de 2028 (R5 diz que a redução vale em 2027 e 2028, mas a resolução vale só para 2027) e de 2029 em diante (banco tem 8,5). Sem definição: manter, repetir 10,4/10,5 ou não ter linha (400)?
- **P4:** Simples fora do regime regular: destaca em janeiro e fevereiro? Que alíquota a partir de março? O request não distingue Simples regular de não regular.
- **P5:** total absoluto do serviço financeiro (10,85%) e demais overrides continuam com a nova referência?
- **P6:** entrada em janeiro e fevereiro gera crédito de IBS/CBS?
- **P7:** reenvio/recálculo deve usar a data do faturamento original ou a do dia?
