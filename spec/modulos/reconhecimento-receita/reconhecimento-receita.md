# Reconhecimento de Receita (CPC 47) no SYAX: plano e parecer

**Última atualização:** 28 de dezembro de 2026

> **v10 (28/12/2026):** revisão do Sprint 1 contra o código. Ajustes nas seções 3, 5, 6.2.1 e 14: códigos fiscais na validação de referências, `nbs` com 9 posições, `precoIndividual` maior que zero, CORS também em produção, escopo de documentos e endpoints do Sprint 1 e roteiro de teste antes do código. **Sem revalidação pelo VALIDATOR.**

> **Estado:** proposta. Nada implementado, compilado ou testado. Plano na **v9**: a v5 resolveu os 17 achados (R1 a R17) do VALIDATOR, a v6 aplicou as decisões P11 a P15, a v7, os complementos do dono (seção 21), a v8, a nova regra de aprovação e a da fatura `A_VISTA` (seção 22), e a v9, os achados N1 a N9 do VALIDATOR sobre a v8 (seção 23). O VALIDATOR conferiu a v9 (N1 a N9 resolvidos, Sprint 1 liberado) e achou um ponto, já corrigido em `valor_a_reembolsar`. DDL e SQL nunca foram executados.
>
> **Confirmado em 26/12/2026:** os 240 do upgrade (seção 6.6) são o preço dos 9 meses restantes; passa por aprovação toda revisão em que o cliente passe a pagar menos, com ou sem CM, e toda revisão com crédito ou desconto informado (P06).
>
> **Decisões:** P11 a P15 foram decididas (seção 10). Só segue pendente a validação do contador (P02), que agora inclui o estorno de receita da P14 e a data do CM da P15.

26 de dezembro de 2026. Nada foi compilado, executado nem testado.

Os ajustes N1 a N6 (seção 17), as decisões do dono do produto (seção 18) os ajustes R1 a R17 (seção 19) as decisões P11 a P15 (seção 20) os complementos das seções 21 e 22 e os achados da seção 23 foram aplicados. O VALIDATOR revisou até a v9; os ajustes da v9 **não foram revalidados**. A tabela de validação abaixo se refere à v1 e à v2. Nos itens D sem dependência de código, EXISTE significa que o pressuposto é compatível com o código. Caminhos abreviados: OPS = operacoes-service/src/main/java/com/l/erp/operacoesservice; EMI = emissao-fiscal-service/src/main/java/com/l/erp/emissaofiscalservice; LB = liquibase-service/src/main/resources/db/changelog; CONST = common/.../util/Constants.java.

---

# Plano v9: Reconhecimento de Receita (CPC 47 / IFRS 15) no SYAX

Data: 26 de dezembro de 2026. Revisado a partir dos pareceres do VALIDATOR sobre a v1, a v2 e a v4 e das decisões do dono do produto (seção 10); o PLANNER continua **sem ler o código**. Nada foi compilado, executado nem testado.

| Convenção | Significado |
|---|---|
| **Vnn** | Item que dependia do código. Fato confirmado pelo parecer na seção 11; o que segue sem evidência está como **PENDENTE** |
| **Dnn** | Decisão de projeto. Lista na seção 1 |
| **Pnn** | Decisão do dono do produto. Seção 10, com o estado de cada uma |
| **Ann** | Achado do VALIDATOR que o plano v1 não previa |
| **Rnn** | Achado do VALIDATOR sobre a v4. Seção 19 |
| **NOVO** | Nome proposto por este plano: tudo no schema `receita`, no tópico `receita.*`, nas rotas `/api/v1/receita/*` e nas permissões `RECEITA_*` |

---

## 1. Decisões de projeto

| ID | Decisão | Motivo |
|---|---|---|
| D01 | O módulo vive no `operacoes-service`, na convenção camada/domínio: `domain/receita`, `repository/receita`, `services/receita` (NOVOS), com schema próprio `receita` (NOVO) | Seção 2. O filtro de tenant só alcança `..services..` e `..repository..` |
| D02 | Atende os contratos **dos tenants com os clientes deles**. Se o SYAX quiser controlar a própria receita, cadastra-se como um tenant comum e lança pelo módulo, sem integração (P01) | O billing cobra os tenants do SYAX, que é outro domínio (V05) |
| D03 | Documento (INV/CM) movimenta **só** Clientes × Receita Diferida. Cronograma movimenta **só** Receita Diferida × Receita | Atende o requisito 4 e elimina lançamentos especiais por tipo de revisão |
| D04 | Uma única fórmula de revisão para todos os tipos: `resíduo = documentos − cronograma mantido` (seção 6) | Um só caminho de código e de teste |
| D05 | A ativação do contrato é a revisão nº 0 (`INICIAL`) | Toda linha de cronograma e todo documento têm uma revisão de origem |
| D06 | Passado imutável: linha `RECONHECIDO` nunca muda e `lancamento` é append-only por trigger. Correção entra na primeira competência aberta | Requisito 3 |
| D07 | Competência mensal, com **pro rata por dia no primeiro e no último mês**. Mês cheio pesa 1; mês parcial pesa dias cobertos ÷ dias do mês (P03) | Requisito 1. Meses cheios continuam com parcelas iguais |
| D08 | Arredondamento por **acumulado**, em centavos, HALF_UP. A mesma função rateia por mês e por obrigação | A soma fecha sempre, sem "jogar a sobra na última parcela" |
| D09 | Idempotência contábil por **constraint UNIQUE no PostgreSQL**, não por Redis | A garantia fica na mesma transação do lançamento |
| D10 | Serialização por tenant com `SELECT ... FOR UPDATE` em `config_tenant` | Evita corrida entre revisão, emissão e fechamento. Teto: uma operação de escrita por vez em cada tenant; trocar por lock por contrato se virar gargalo |
| D11 | Fatura futura já nasce como documento `PREVISTO`; a emissão muda para `EMITIDO` | Dispensa uma tabela de plano de faturamento |
| D12 | `documento.nfse_status` é a própria fila de envio ao emissor; não há coluna nem tabela de outbox | O emissor é chamado por REST e não consome evento (V15). O único evento do módulo não tem consumidor hoje |
| D13 | O fechamento da competência é o próprio job de reconhecimento. Sem reabertura | Um estado a menos |
| D14 | Fechamento em SQL set-based (`INSERT ... SELECT`), uma transação por tenant e competência | Não carrega linhas no heap (o heap real em produção é de 320 MB) |
| D15 | NFS-e por **REST assíncrono após o commit**: o emissor responde 202 e o desfecho chega por evento e por consulta. Cálculo de ISS por REST no fiscal-service | É o padrão que o faturamento de pedidos já usa (V15, V22). Nenhuma chamada HTTP ocorre com a trava do tenant aberta |
| D16 | Ativo de contrato não tem conta própria no MVP: saldo devedor de Receita Diferida **por contrato** é apresentado como ativo de contrato no relatório | CPC 47, itens 105 a 107, com a menor modelagem possível |
| D17 | O preço da transação é o valor do serviço **sem** tributos cobrados "por fora" (IBS/CBS) | CPC 47, item 47 (valores cobrados em nome de terceiros) |
| D18 | Revisão `CANCELAMENTO`, `CREDITO_SERVICO`, com crédito ou desconto informado, ou em que o cliente passe a pagar menos (6.2.5) nasce `PENDENTE_APROVACAO` e só é aplicada por quem tem `RECEITA_REVISAO_APROVAR`; enquanto pendente, não altera contrato, cronograma nem documentos; só retém a emissão das faturas que ela pode cancelar (P11). A regra é fixa no código, sem configuração (P06) | Status + permissão é o padrão de compras (V13). Exigir em todas, no futuro, é ampliar a lista |
| D20 | Renovação automática é mais um tipo de revisão (`RENOVACAO`), criada por rotina diária (P07) | Reusa o algoritmo, a trava e a chave de idempotência |
| D19 | FKs internas compostas com `tenant_id` | O banco impede vínculo entre tenants, mesmo com bug na aplicação |
| D21 | **Solicitar** e **aplicar** são operações separadas (6.2). A chave de idempotência só é checada ao solicitar; aplicar relê a revisão com a trava do tenant | Aprovar não pode cair no replay da própria solicitação (R1) |
| D22 | No máximo **uma revisão pendente por contrato**; enquanto existir, o contrato só aceita revisão `USO` | `USO` cria obrigação e fatura próprias e não toca nas demais. Fora ela, nada muda no contrato entre o pedido e a aprovação, então não é preciso reservar saldo nem fundir revisões (R4, R10) |

---

## 2. Onde o módulo vive

| Opção | A favor | Contra | Veredito |
|---|---|---|---|
| Serviço novo | Deploy e falha isolados | Mais um container, pipeline, rota, registro e health; teria de recriar os clients de cadastro, fiscal e emissão | Não no MVP |
| **`operacoes-service`** | Já existe, já fatura e já tem os clients de cadastro, fiscal e emissão (V01, V15, V22); nenhum container novo | Compartilha heap de 320 MB com vendas, compras e estoque | **Recomendado (D01)** |
| `billing-service` | Já tem Redis, locks e webhooks | Domínio errado: só cobra os tenants do SYAX (V05) | Rejeitado |

| Fato | Consequência |
|---|---|
| `operacoes-service` existe: porta 8089, schemas `vendas`, `compras`, `estoque`, no CI e no compose de produção (V01) | Só acrescentar pacotes e schema |
| A spec do financeiro põe AP/AR e contabilidade em um `financeiro-service` futuro (V14, V16) | O módulo não depende de AR local; `receita.lancamento` é razão auxiliar que um dia alimentará o contábil |
| O O2C já fatura serviço e emite NFS-e por pedido (A06) | **O MVP cobre só receita de contrato.** Pedidos ficam fora do módulo e dos relatórios (P10) |

Regra de isolamento: o domínio `receita` não lê tabelas de outros schemas nem expõe suas entidades.

---

## 3. DDL PostgreSQL

Confirmado: `tenant_id BIGINT` (V02), PK `UUID` e enum como string (V03), colunas `created_at`, `updated_at`, `created_by`, `last_updated_by` (V04). `created_by` e `last_updated_by` são `uuid`, como em `vendas`. **DDL não executado.**

```sql
CREATE SCHEMA IF NOT EXISTS receita;

-- 1 linha por tenant que usa o módulo. Também é o lock de serialização (D10).
CREATE TABLE receita.config_tenant (
  tenant_id              BIGINT PRIMARY KEY,
  ativo                  BOOLEAN     NOT NULL DEFAULT TRUE,
  competencia_inicial    DATE        NOT NULL CHECK (EXTRACT(DAY FROM competencia_inicial) = 1),
  proximo_numero_doc     BIGINT      NOT NULL DEFAULT 1,
  -- códigos do plano de contas do tenant, usados só na exportação (V14)
  conta_clientes         VARCHAR(30),
  conta_receita_diferida VARCHAR(30),
  conta_receita          VARCHAR(30),
  created_at             TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by             UUID,
  updated_at             TIMESTAMPTZ,
  last_updated_by        UUID
);

CREATE TABLE receita.contrato (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id           BIGINT      NOT NULL REFERENCES receita.config_tenant (tenant_id),
  numero              VARCHAR(40) NOT NULL,
  cliente_id          UUID        NOT NULL,          -- cadastro (V06), sem FK entre schemas
  estabelecimento_id  UUID,                          -- emitente da NFS-e (V07)
  data_inicio         DATE        NOT NULL,
  data_fim            DATE        NOT NULL,
  periodicidade       VARCHAR(10) NOT NULL CHECK (periodicidade IN ('A_VISTA','MENSAL')),
  status              VARCHAR(12) NOT NULL DEFAULT 'RASCUNHO'
                      CHECK (status IN ('RASCUNHO','ATIVO','ENCERRADO','CANCELADO')),
  renovacao_meses     INT CHECK (renovacao_meses BETWEEN 1 AND 60), -- nulo = não renova sozinho (P07)
  obrigacoes_rascunho JSONB,                         -- linhas informadas no POST; viram obrigacao ao ativar
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by          UUID,
  updated_at          TIMESTAMPTZ,
  last_updated_by     UUID,
  CHECK (data_fim >= data_inicio),
  CHECK ((status = 'RASCUNHO') = (obrigacoes_rascunho IS NOT NULL)),
  UNIQUE (tenant_id, id),
  UNIQUE (tenant_id, numero)
);

CREATE TABLE receita.revisao (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id           BIGINT      NOT NULL,
  contrato_id         UUID        NOT NULL,
  sequencia           INT         NOT NULL,          -- 0 = INICIAL (D05)
  tipo                VARCHAR(20) NOT NULL CHECK (tipo IN
                      ('INICIAL','UPGRADE','DOWNGRADE','ADD_ON','CANCELAMENTO','CREDITO_SERVICO','USO',
                       'RENOVACAO')),
  data_efetiva        DATE        NOT NULL,          -- primeiro dia do novo regime (P03)
  status              VARCHAR(22) NOT NULL CHECK (status IN
                      ('PENDENTE_APROVACAO','APLICADA','REJEITADA')),
  idempotency_key     VARCHAR(80) NOT NULL,
  solicitacao         JSONB       NOT NULL,          -- corpo recebido, para auditoria e aplicação pós-aprovação
  motivo              VARCHAR(500),                  -- 15 a 255 obrigatório quando há crédito ou desconto (N6, P05)
  decidido_por        UUID,                          -- aprovador, autor que desistiu ou SYSTEM_ACTOR_ID (expirada)
  decidido_em         TIMESTAMPTZ,
  motivo_decisao      VARCHAR(500),                  -- obrigatório na rejeição
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by          UUID,
  updated_at          TIMESTAMPTZ,
  last_updated_by     UUID,
  aplicada_em         TIMESTAMPTZ,
  UNIQUE (tenant_id, id),
  UNIQUE (tenant_id, contrato_id, sequencia),
  UNIQUE (tenant_id, idempotency_key),
  CHECK (status <> 'APLICADA' OR aplicada_em IS NOT NULL),
  CHECK (status <> 'REJEITADA' OR num_nonnulls(decidido_por, decidido_em, motivo_decisao) = 3),
  FOREIGN KEY (tenant_id, contrato_id) REFERENCES receita.contrato (tenant_id, id)
);
-- uma pendente por contrato (D22); também atende a fila do aprovador
CREATE UNIQUE INDEX ux_revisao_pendente ON receita.revisao (tenant_id, contrato_id)
  WHERE status = 'PENDENTE_APROVACAO';

CREATE TABLE receita.obrigacao (
  id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id           BIGINT        NOT NULL,
  contrato_id         UUID          NOT NULL,
  revisao_id          UUID          NOT NULL,        -- revisão que criou
  encerrada_por_id    UUID,                          -- revisão que encerrou
  continua_de_id      UUID,                          -- extensão do contrato: linha que esta prolonga (P13)
  produto_id          UUID          NOT NULL,        -- cadastro: produto com tipo SERVICO (V08)
  codigo_tributacao_nacional VARCHAR(6) NOT NULL,    -- cópia do cadastro; com nbs, separa documentos (N1)
  nbs                 VARCHAR(9),                    -- cópia do cadastro (mesmo tamanho de Produto.nbs)
  descricao           VARCHAR(200)  NOT NULL,
  tipo                VARCHAR(10)   NOT NULL CHECK (tipo IN ('LINEAR','USO')),
  data_inicio         DATE          NOT NULL,
  data_fim            DATE          NOT NULL CHECK (data_fim >= data_inicio),
  preco               NUMERIC(15,2) NOT NULL CHECK (preco >= 0), -- contratado para o prazo; base da renovação
  preco_individual    NUMERIC(15,2) NOT NULL CHECK (preco_individual > 0), -- preço de venda isolado, prazo todo; é peso de rateio
  valor_alocado       NUMERIC(15,2) NOT NULL,        -- parte do preço da transação na criação
  created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by          UUID,
  updated_at          TIMESTAMPTZ,
  last_updated_by     UUID,
  UNIQUE (tenant_id, id),
  FOREIGN KEY (tenant_id, contrato_id)      REFERENCES receita.contrato (tenant_id, id),
  FOREIGN KEY (tenant_id, revisao_id)       REFERENCES receita.revisao  (tenant_id, id),
  FOREIGN KEY (tenant_id, encerrada_por_id) REFERENCES receita.revisao  (tenant_id, id),
  FOREIGN KEY (tenant_id, continua_de_id)   REFERENCES receita.obrigacao (tenant_id, id)
);

CREATE TABLE receita.documento (
  id                    UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id             BIGINT        NOT NULL,
  contrato_id           UUID          NOT NULL,
  revisao_id            UUID          NOT NULL,
  tipo                  VARCHAR(3)    NOT NULL CHECK (tipo IN ('INV','CM')),
  documento_original_id UUID,
  numero                BIGINT,                      -- atribuído na emissão
  status                VARCHAR(10)   NOT NULL CHECK (status IN ('PREVISTO','EMITIDO','CANCELADO')),
  data_prevista         DATE          NOT NULL,      -- INV: vencimento; CM: max(data efetiva, hoje) (P15)
  data_emissao          DATE,
  valor_total           NUMERIC(15,2) NOT NULL CHECK (valor_total > 0), -- sempre positivo; o tipo dá o sinal
  valor_pago            NUMERIC(15,2) NOT NULL DEFAULT 0 CHECK (valor_pago >= 0),
  origem                VARCHAR(12)   NOT NULL DEFAULT 'MODULO' CHECK (origem IN ('MODULO','IMPLANTACAO')),
  nfse_status           VARCHAR(20)   NOT NULL DEFAULT 'NAO_SOLICITADA' CHECK (nfse_status IN
                        ('NAO_SOLICITADA','SOLICITADA','AUTORIZADA','REJEITADA','ERRO','CANCELADA','SUBSTITUIDA',
                         'ACAO_MANUAL','NAO_APLICAVEL')),
  documento_fiscal_id   UUID,                        -- id no emissao-fiscal-service (V15); no CM, a nota substituta (P05)
  tentativa             INT           NOT NULL DEFAULT 1, -- compõe a Idempotency-Key (A05)
  retido_por_id         UUID,                        -- revisão que segura a emissão enquanto pendente (P11)
  created_at            TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by            UUID,
  updated_at            TIMESTAMPTZ,
  last_updated_by       UUID,
  UNIQUE (tenant_id, id),
  UNIQUE (tenant_id, numero),
  CHECK ((tipo = 'CM') = (documento_original_id IS NOT NULL)),
  CHECK (status <> 'EMITIDO' OR (numero IS NOT NULL AND data_emissao IS NOT NULL)),
  FOREIGN KEY (tenant_id, contrato_id)           REFERENCES receita.contrato  (tenant_id, id),
  FOREIGN KEY (tenant_id, revisao_id)            REFERENCES receita.revisao   (tenant_id, id),
  FOREIGN KEY (tenant_id, documento_original_id) REFERENCES receita.documento (tenant_id, id),
  FOREIGN KEY (tenant_id, retido_por_id)         REFERENCES receita.revisao   (tenant_id, id)
);
CREATE INDEX ix_documento_a_emitir   ON receita.documento (tenant_id, data_prevista) WHERE status = 'PREVISTO';
-- INV: emissão e conferência; CM: cancelamento ou substituição da nota vigente (N5, P05)
CREATE INDEX ix_documento_fila_nfse ON receita.documento (tipo, data_emissao)
  WHERE status = 'EMITIDO' AND nfse_status IN ('NAO_SOLICITADA','SOLICITADA');
CREATE UNIQUE INDEX ux_documento_fiscal ON receita.documento (tenant_id, documento_fiscal_id)
  WHERE documento_fiscal_id IS NOT NULL;
CREATE INDEX ix_documento_contrato   ON receita.documento (tenant_id, contrato_id);

-- vínculo fatura <-> obrigação (requisito 2)
CREATE TABLE receita.documento_item (
  tenant_id    BIGINT        NOT NULL,
  documento_id UUID          NOT NULL,
  obrigacao_id UUID          NOT NULL,
  valor        NUMERIC(15,2) NOT NULL CHECK (valor > 0),
  coberto_ate  DATE          NOT NULL,             -- último dia cobrado pelo item (6.2.2)
  created_at   TIMESTAMPTZ   NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, documento_id, obrigacao_id),
  FOREIGN KEY (tenant_id, documento_id) REFERENCES receita.documento (tenant_id, id),
  FOREIGN KEY (tenant_id, obrigacao_id) REFERENCES receita.obrigacao (tenant_id, id)
);

CREATE TABLE receita.cronograma (
  id                 UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id          BIGINT        NOT NULL,
  contrato_id        UUID          NOT NULL,
  obrigacao_id       UUID          NOT NULL,
  revisao_id         UUID          NOT NULL,
  substituido_por_id UUID,
  competencia        DATE          NOT NULL CHECK (EXTRACT(DAY FROM competencia) = 1),
  tipo               VARCHAR(8)    NOT NULL CHECK (tipo IN ('NORMAL','AJUSTE')),
  valor              NUMERIC(15,2) NOT NULL,         -- pode ser negativo (estorno por catch-up)
  status             VARCHAR(12)   NOT NULL DEFAULT 'PREVISTO'
                     CHECK (status IN ('PREVISTO','RECONHECIDO','SUBSTITUIDO')),
  created_at         TIMESTAMPTZ NOT NULL DEFAULT now(),
  created_by         UUID,
  updated_at         TIMESTAMPTZ,
  last_updated_by    UUID,
  UNIQUE (tenant_id, id),
  CHECK ((status = 'SUBSTITUIDO') = (substituido_por_id IS NOT NULL)),
  FOREIGN KEY (tenant_id, contrato_id)        REFERENCES receita.contrato  (tenant_id, id),
  FOREIGN KEY (tenant_id, obrigacao_id)       REFERENCES receita.obrigacao (tenant_id, id),
  FOREIGN KEY (tenant_id, revisao_id)         REFERENCES receita.revisao   (tenant_id, id),
  FOREIGN KEY (tenant_id, substituido_por_id) REFERENCES receita.revisao   (tenant_id, id)
);
CREATE UNIQUE INDEX ux_cronograma_normal ON receita.cronograma (tenant_id, obrigacao_id, competencia)
  WHERE tipo = 'NORMAL' AND status <> 'SUBSTITUIDO';
CREATE UNIQUE INDEX ux_cronograma_ajuste ON receita.cronograma (tenant_id, obrigacao_id, revisao_id)
  WHERE tipo = 'AJUSTE';
CREATE INDEX ix_cronograma_fechar   ON receita.cronograma (tenant_id, competencia) WHERE status = 'PREVISTO';
CREATE INDEX ix_cronograma_contrato ON receita.cronograma (tenant_id, contrato_id);

-- razão auxiliar: 1 linha = 1 partida dobrada
CREATE TABLE receita.lancamento (
  id            UUID PRIMARY KEY DEFAULT gen_random_uuid(),
  tenant_id     BIGINT        NOT NULL,
  contrato_id   UUID          NOT NULL,
  competencia   DATE          NOT NULL CHECK (EXTRACT(DAY FROM competencia) = 1),
  conta_debito  VARCHAR(20)   NOT NULL CHECK (conta_debito  IN ('CLIENTES','RECEITA_DIFERIDA','RECEITA')),
  conta_credito VARCHAR(20)   NOT NULL CHECK (conta_credito IN ('CLIENTES','RECEITA_DIFERIDA','RECEITA')),
  valor         NUMERIC(15,2) NOT NULL CHECK (valor > 0),
  documento_id  UUID,
  cronograma_id UUID,
  created_at    TIMESTAMPTZ   NOT NULL DEFAULT now(),
  CHECK (conta_debito <> conta_credito),
  CHECK (num_nonnulls(documento_id, cronograma_id) = 1),
  UNIQUE (tenant_id, documento_id),                  -- idempotência (D09)
  UNIQUE (tenant_id, cronograma_id),                 -- idempotência (D09)
  FOREIGN KEY (tenant_id, contrato_id)   REFERENCES receita.contrato   (tenant_id, id),
  FOREIGN KEY (tenant_id, documento_id)  REFERENCES receita.documento  (tenant_id, id),
  FOREIGN KEY (tenant_id, cronograma_id) REFERENCES receita.cronograma (tenant_id, id)
);
CREATE INDEX ix_lancamento_rel ON receita.lancamento (tenant_id, competencia, contrato_id);

CREATE FUNCTION receita.bloquear_alteracao() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'receita.lancamento é append-only'; END $$;
CREATE TRIGGER tg_lancamento_imutavel BEFORE UPDATE OR DELETE ON receita.lancamento
  FOR EACH ROW EXECUTE FUNCTION receita.bloquear_alteracao();

CREATE TABLE receita.fechamento (
  tenant_id         BIGINT        NOT NULL REFERENCES receita.config_tenant (tenant_id),
  competencia       DATE          NOT NULL CHECK (EXTRACT(DAY FROM competencia) = 1),
  qtd_linhas        INT           NOT NULL,
  valor_reconhecido NUMERIC(17,2) NOT NULL,
  created_at        TIMESTAMPTZ   NOT NULL DEFAULT now(),
  PRIMARY KEY (tenant_id, competencia)
);
```

| Ponto | Tratamento |
|---|---|
| Expurgo de tenant | Não foi encontrada rotina de expurgo (V10); se for criada, terá de tratar o trigger append-only |
| Um código fiscal por documento | Uma NFS-e não aceita `codigo_tributacao_nacional` ou `nbs` diferentes (A03, N1). O serviço agrupa os itens por esse par (`nbs` nulo é um valor próprio) e gera um documento por grupo e vencimento (P09) |
| Σ CM ≤ INV original | Conta os CM `EMITIDO` e `PREVISTO`. Validado no serviço, com a linha do tenant travada (D10). CHECK não alcança outras linhas |
| Vários INV creditados | Um CM por INV original; créditos da mesma INV em obrigações diferentes viram itens do mesmo CM |
| Liquibase | `db/changelog/receita/receita-schema-001.yaml` com `dbms: postgresql` e `rollback`, incluído no master (V09). O 001 cria o schema. Trigger e função exigem `splitStatements: false`; serão os primeiros do projeto |
| Filtro por tenant | Entidades estendem `BaseTenantEntity`; busca por ID sempre com `findByIdAndTenantId`, porque `findById` não é filtrado (V02). FKs compostas como segunda barreira (D19) |
| Violação de UNIQUE | Não há handler e viraria 500: checar antes e devolver 409 com `BusinessException` (V24) |
| Desistência e expiração | Usam `REJEITADA`, sem status próprio; `decidido_por` e `motivo_decisao` dizem qual foi o caso. `SYSTEM_ACTOR_ID` é um UUID válido: `new UUID(0L, 0L)` (`common/.../util/Constants.java:18`) |
| INV `CANCELADO` ou reduzida | A `CANCELADO` **mantém itens e `valor_total`** de quando valia; só muda o status, então `valor_total > 0` nunca é violado. Na reduzida, valor anterior e novo, por item, vão no evento de auditoria |
| Exportação LGPD | Acrescentar `"receita"` em `EXPORT_SCHEMAS`, com rótulo e teste, no Sprint 1 (V10). Por isso todas as tabelas têm `created_at` |

---

## 4. Eventos Kafka

Padrão confirmado (V11): nome `dominio.entidade.fato`, declarado em `Constants`; valor `String` JSON; payload em `snake_case` com `event_id` no operacoes; `acks=1`; correlationId por interceptor do `common`; sem envelope em headers.

| Tópico | Situação | Produtor | Consumidor | Quando |
|---|---|---|---|---|
| `emissao.documento.evento` | EXISTE (V15) | emissao-fiscal-service | operacoes (`receita`), consumidor NOVO | Desfecho da NFS-e; localiza por `documento_fiscal_id` |
| `audit.events` | EXISTE (V17) | operacoes | auth-service | Toda gravação; ações em `Constants`; job usa `SYSTEM_ACTOR_ID` |
| `receita.documento.emitido` | NOVO, **contrato definido, publicação fora do MVP** | operacoes (`receita`) | Nenhum hoje; AR futuro (V16) | INV ou CM passa a `EMITIDO` |

Consumido, `emissao.documento.evento` (campos confirmados): `documentoId`, `tenantId`, `emitenteId`, `documento`, `serie`, `numero`, `status`, `mensagem`, `tentativasAssinatura`.

Contrato de `receita.documento.emitido` (chave = `documento_id`), a publicar quando houver consumidor:

```json
{
  "event_id": "uuid", "ocorrido_em": "2027-04-01T09:00:00Z",
  "tenant_id": 42, "estabelecimento_id": "uuid", "cliente_id": "uuid",
  "contrato_id": "uuid", "documento_id": "uuid", "tipo": "CM", "numero": 57,
  "documento_original_id": "uuid", "credito_total_do_original": false,
  "data_emissao": "2027-04-01", "competencia": "2027-04",
  "valor_servico": "90.00", "valor_a_reembolsar": "0.00",
  "itens": [{ "obrigacao_id": "uuid", "produto_id": "uuid", "descricao": "Plano Básico", "valor": "90.00" }]
}
```

| Regra | Detalhe |
|---|---|
| Consumidor | O operacoes hoje só produz. O Sprint 5 inclui a configuração de consumer com DLT, no padrão do cadastro (A02) |
| Evento sem documento correspondente | Ignorar: o tópico também carrega notas de pedidos |
| Evento repetido ou fora de ordem | Atualizar pelo estado do emissor; a consulta periódica (seção 9.2) corrige o que se perdeu |
| `valor_a_reembolsar` | Saldo credor do cliente: `max(0, Σ valor_pago − (Σ INV − Σ CM))` do contrato, com INV não `CANCELADO`, `EMITIDO` ou de vencimento até a data efetiva, e todo CM não cancelado. Vale para **toda revisão com crédito** (P14). No MVP sai na simulação e na resposta da API. **Teste:** `MENSAL` de 10, três meses pagos, cancelamento em 01/04 com crédito de 10 em março ⇒ 10,00 (a fatura de 01/04, cancelada, não entra na soma) |
| Dados pessoais | Só IDs |
| Lançamentos contábeis | Sem evento no MVP: não há consumidor (V14) |

---

## 5. APIs REST e permissões

| Tema | Regra confirmada |
|---|---|
| Rota (V18) | Prefixo `/api/v1/receita/**`, acrescentado ao predicado `Path=` do `operacoes-service` no gateway, antes do cadastro |
| Permissão (V19) | `DOMINIO_ACAO`, com `_VISUALIZAR` para leitura; `@PreAuthorize("hasAuthority('...')")` |
| Seed (V19) | `auth-schema-026`, `scope='TENANT'`, **com concessão ao `PROPRIETARIO`**: tenants existentes não ganham permissão nova sozinhos. Sem restrição por plano comercial (P08) |
| CORS (A08) | Acrescentar `Idempotency-Key` em dois lugares: no default de `CorsConfig` e em `cors.allowed-headers` de `application-prod.properties`, que substitui o default |

| Método e rota (NOVOS, sob `/api/v1`) | Permissão (NOVA) | Observação |
|---|---|---|
| `PUT /receita/config` | `RECEITA_CONFIG_EDITAR` | Competência inicial e códigos de conta |
| `GET /receita/contratos` e `/{id}` | `RECEITA_CONTRATO_VISUALIZAR` | Paginado. Filtro `renovaAte` e, nos que renovam, o preço previsto (P07) |
| `POST /receita/contratos` | `RECEITA_CONTRATO_CRIAR` | Cria em RASCUNHO; as linhas ficam em `obrigacoes_rascunho`, sem gravar `obrigacao` (corpo abaixo). `numero` repetido: 409. Valida no cadastro: cliente e produtos por `POST /api/v1/interno/referencias/validar`; estabelecimento por `GET /api/v1/estabelecimentos/proprio?estabelecimentoId=` (V06, N3) |
| `PUT /receita/contratos/{id}` | `RECEITA_CONTRATO_CRIAR` | Só em RASCUNHO: substitui o corpo inteiro |
| `POST /receita/contratos/{id}/ativar` | `RECEITA_CONTRATO_ATIVAR` | Sem corpo e sem header: o servidor usa a chave `INICIAL:{contratoId}`. Gera revisão 0, obrigações, cronograma e documentos. Repetir devolve a mesma revisão |
| `GET /receita/contratos/{id}/cronograma` | `RECEITA_CONTRATO_VISUALIZAR` | Inclui as linhas substituídas, por revisão |
| `POST /receita/contratos/{id}/revisoes/simular` | `RECEITA_REVISAO_CRIAR` | Mesmo cálculo, sem gravar. Devolve a composição do **total final do contrato** (6.2.1) e `exigeAprovacao`, com o motivo e a variação do valor (6.2.5) |
| `POST /receita/contratos/{id}/revisoes` | `RECEITA_REVISAO_CRIAR` | `Idempotency-Key` obrigatória; mesma chave com outro corpo devolve **409** (V25). `201` aplicada ou `202` pendente; **409** se o contrato já tem pendente. Validações na 6.2.1. `motivo` obrigatório, de 15 a 255 caracteres, quando a revisão tiver crédito ou desconto (N6, P05) |
| `PUT /receita/contratos/{id}/renovacao` | `RECEITA_RENOVACAO_EDITAR` | `renovacaoMeses`: número de meses, ou nulo para não renovar (P07) |
| `GET /receita/revisoes` | `RECEITA_REVISAO_VISUALIZAR` | Paginado. Filtros `status` e `contratoId`; com `status=PENDENTE_APROVACAO` é a fila do aprovador, da mais antiga para a mais nova, com os dias parados e a data em que expira (nula em `CANCELAMENTO`, P12) |
| `GET /receita/revisoes/{id}` | `RECEITA_REVISAO_VISUALIZAR` | Pedido original, autor, decisão. Se pendente, traz a **simulação refeita na hora** (mesmo cálculo de `simular`) ou o motivo pelo qual não pode mais ser aplicada, e as faturas retidas, com quantidade e valor que sairão se for reprovada |
| `POST /receita/revisoes/{id}/aprovar` e `/reprovar` | `RECEITA_REVISAO_APROVAR` | Só em `PENDENTE_APROVACAO`, senão 409. Aprovar revalida e recalcula com a competência aberta do momento (V13); se a validação falhar, 409 e continua pendente. `motivoDecisao` obrigatório ao reprovar |
| `POST /receita/revisoes/{id}/desistir` | `RECEITA_REVISAO_CRIAR` | Só o autor, só em `PENDENTE_APROVACAO`; vira `REJEITADA` |
| `GET /receita/documentos` e `/{id}` | `RECEITA_DOCUMENTO_VISUALIZAR` | |
| `POST /receita/documentos/{id}/baixa` | `RECEITA_DOCUMENTO_BAIXAR` | Baixa manual; não existe AR (V16) |
| `POST /receita/documentos/{id}/reenviar-nfse` | `RECEITA_DOCUMENTO_REENVIAR` | Só em `REJEITADA`, ou em `ERRO` sem `documento_fiscal_id`; incrementa `tentativa` (A05, N2) |
| `POST /receita/fechamentos` | `RECEITA_FECHAMENTO_EXECUTAR` | Reexecução manual para o próprio tenant |
| `GET /receita/fechamentos` | `RECEITA_RELATORIO_VISUALIZAR` | |
| `GET /receita/relatorios/receita` | `RECEITA_RELATORIO_VISUALIZAR` | Filtros: contrato, competência de/até |
| `GET /receita/lancamentos.csv` | `RECEITA_LANCAMENTO_EXPORTAR` | Para o contador; gerado em streaming |

Corpo de `POST /receita/contratos` (exemplo a da seção 6):

```json
{
  "numero": "CT-2027-001", "clienteId": "uuid", "estabelecimentoId": null,
  "dataInicio": "2027-01-01", "dataFim": "2027-12-31",
  "periodicidade": "A_VISTA", "renovacaoMeses": 12,
  "novasObrigacoes": [{ "produtoId": "uuid", "descricao": "Plano Básico", "dataFim": null,
                        "preco": "120.00", "precoIndividual": "120.00" }]
}
```

`novasObrigacoes` tem o mesmo formato da revisão, com ao menos uma linha, todas `LINEAR` e com início em `dataInicio`. Ao ativar, o conteúdo de `obrigacoes_rascunho` vai para `revisao.solicitacao` da revisão 0, as linhas viram `obrigacao` e a coluna fica nula.

Corpo de uma revisão (exemplo b da seção 6):

```json
{
  "tipo": "UPGRADE", "dataEfetiva": "2027-04-01", "novaDataFimContrato": null,
  "obrigacoesEncerradas": ["uuid-basico"],
  "creditos": [{ "documentoOriginalId": "uuid-inv-1", "obrigacaoId": "uuid-basico", "valor": "90.00" }],
  "novasObrigacoes": [{ "produtoId": "uuid", "descricao": "Plano Pro", "dataFim": null,
                        "preco": "240.00", "precoIndividual": "240.00" }],
  "motivo": "Upgrade de plano"
}
```

`dataFim` é opcional: nulo **usa o fim do contrato** (o fim novo, se a revisão tiver `novaDataFimContrato`); informado, muda o prazo só naquele caso (P04), sempre até o fim do contrato. Para passar dele, a mesma revisão precisa estender o contrato com `novaDataFimContrato` (P13, 6.2.4). `preco` é o valor do período da obrigação, não o preço anual de tabela.

| Campo | Regra |
|---|---|
| `creditos[].obrigacaoId` | Obrigatório. É a obrigação creditada e vira o `documento_item` do CM |
| `creditos[].documentoOriginalId` | INV `EMITIDO` ou `PREVISTO`. Emitida: gera CM. **Ainda não emitida: o valor é abatido do próprio item, sem CM**, porque CM exige INV emitida (6.2.2). O corpo é o mesmo, e vale o status da INV no momento de aplicar |
| `naturezaCredito` | Obrigatório em `CREDITO_SERVICO` e recusado nos demais tipos: `FALHA_PASSADA` (catch-up) ou `DESCONTO_FUTURO` (prospectivo) |
| `creditos` | Obrigatório em `CREDITO_SERVICO`; opcional em `UPGRADE`, `DOWNGRADE` e `CANCELAMENTO`; recusado em `ADD_ON` e `USO` |
| `obrigacoesEncerradas` | Obrigatório em `UPGRADE` e `DOWNGRADE`. Em `CANCELAMENTO`, ausente = todas as `LINEAR` ativas no momento de aplicar; informado = cancelamento parcial. Recusado nos demais tipos |
| `novasObrigacoes` | Obrigatório em `UPGRADE`, `DOWNGRADE`, `ADD_ON` e `USO`; recusado nos demais |
| `novaDataFimContrato` | Opcional em `UPGRADE`, `DOWNGRADE` e `ADD_ON`; recusado nos demais. Só estende: precisa ser posterior ao fim atual |
| `USO` | **É a fatura avulsa do módulo**: cria uma obrigação `USO` com início e fim em `dataEfetiva`, que não pode ser futura, e uma INV emitida na hora, seja qual for a periodicidade. Serve ao consumo medido e à cobrança final de serviço prestado e não faturado. `preco` é o valor cheio e `dataFim` não é aceito |

---

## 6. Algoritmo de revisão

### 6.1 Tratamento CPC 47 por tipo

Premissa contábil: assinatura é uma **série** de serviços mensais distintos e substancialmente iguais (item 22(b)), satisfeita ao longo do tempo (item 35(a)). Logo, o que falta entregar é distinto do que já foi entregue.

| Tipo | Item do CPC 47 | Tratamento | Efeito na receita já reconhecida |
|---|---|---|---|
| Add-on a preço de venda individual | 20 | Contrato separado: só soma uma obrigação | Nenhum |
| Add-on com desconto | 21(a) | Prospectivo: realoca o saldo entre todas as obrigações restantes | Nenhum |
| Upgrade / downgrade | 21(a) | Prospectivo: encerra a obrigação antiga e cria a nova | Nenhum |
| Upgrade / downgrade com crédito acima do saldo diferido (P14) | 21(a) e 87 a 90 | Prospectivo até zerar o diferido; o excedente é **catch-up** | Redução em F, só do excedente |
| Extensão do contrato (P13) | 20 | Só soma obrigações de continuação, pelo mesmo preço mensal | Nenhum |
| Cancelamento com reembolso proporcional | 21(a) | Encerra; o crédito consome o saldo diferido | Nenhum |
| Cancelamento com reembolso total ou acima do diferido | 87 a 90 | **Catch-up**: redução do preço de serviço já prestado | Estorno na competência aberta |
| Cancelamento imediato sem reembolso | B44 a B47 (direitos não exercidos) | Não resta obrigação nem devolução: reconhece o saldo de uma vez | Acréscimo na competência aberta |
| Cancelamento no fim do ciclo | n/a | Não é revisão: desliga a renovação automática e o contrato termina na data | Nenhum |
| Renovação automática | 9 e 10 (novo contrato) | Só soma obrigações para o novo período | Nenhum |
| Crédito de serviço por falha passada (SLA), `FALHA_PASSADA` | 85, 88 | **Catch-up** | Redução na competência aberta |
| Crédito de serviço como desconto futuro, `DESCONTO_FUTURO` | 21(a) | Prospectivo: dilui no saldo restante; o que passar do saldo é catch-up (P14) | Nenhum, salvo o excedente |
| Uso medido | 85, B16 | Receita no mês do consumo | Nenhum |
| Modificação de serviço **não** distinto | 21(b) | Catch-up. Fora do MVP (não ocorre em assinatura em série) | n/a |

A validação do contador está **pendente** e virá depois (P02). As referências de itens foram citadas de memória.

### 6.2 Passos

Solicitar e aplicar são separados (D21). Só `solicitar` olha a chave de idempotência; só quem já tem a trava do tenant chama `aplicar`. Cada operação é uma transação.

```
solicitar(contrato, corpo, chave):
  0. antes da transação: valida os produtos novos no cadastro (HTTP)
  1. trava config_tenant do tenant (FOR UPDATE)
  2. se a chave já existe -> mesmo corpo: devolve a revisão existente, em qualquer status; outro corpo: 409
  3. valida (6.2.1)
  4. executa o cálculo sem gravar (falhou -> 409 já no pedido) e decide se exige aprovação (6.2.5)
       sim: grava a revisão PENDENTE_APROVACAO com o corpo em solicitacao e marca
            retido_por_id nas INV PREVISTO que o cálculo altera ou cancela (seção 7) -> 202
       não: grava a revisão já com status APLICADA e aplicada_em = agora, e chama aplicar(revisao) na mesma transação -> 201

aprovar(revisao):
  0. antes da transação: valida de novo os produtos no cadastro (HTTP)
  1. trava config_tenant (FOR UPDATE)
  2. relê a revisão do banco; status diferente de PENDENTE_APROVACAO -> 409
  3. valida de novo (6.2.1); falhou -> 409 e continua pendente
  4. aplicar(revisao); status = APLICADA; preenche aplicada_em, decidido_por e decidido_em

reprovar, desistir e expirar(revisao):
  passos 1 e 2 de aprovar; status = REJEITADA; preenche decidido_por, decidido_em e motivo_decisao
```

Uma chave cuja revisão foi rejeitada continua devolvendo a rejeitada; novo pedido usa chave nova. Ativação e renovação usam `solicitar`, sem exigir aprovação, com chave gerada pelo servidor (`INICIAL:{contratoId}` e a da 7.1). Todas as operações publicam auditoria.

```
aplicar(revisao):                       # trava do tenant já obtida
  2. A = primeira competência aberta = max(fechamento)+1 mês, ou competencia_inicial
     D = data_efetiva;  M = mês de D;  F = max(M, A)
     ativa = LINEAR sem encerrada_por_id e com data_fim >= D
  3. afetadas = obrigações encerradas ou com valor alterado
       ADD_ON a preço individual, USO, RENOVACAO e FALHA_PASSADA -> nenhuma afetada
       encerrar uma linha encerra também as suas continuações (6.2.4)
       ADD_ON com desconto             -> todas as LINEAR ativas
       DESCONTO_FUTURO                 -> as obrigações creditadas
  4. parte_antiga = Σ das afetadas: linha NORMAL do mês M × dias cobertos antes de D / dias cobertos em M
                    (HALF_UP; zero quando D é dia 1)
     linhas NORMAL PREVISTO das afetadas com competencia >= F -> SUBSTITUIDO (AJUSTE nunca é substituído)
  5. documentos:
       remove das INV PREVISTO, com data_prevista >= D, os itens das obrigações encerradas;
       documento que ficaria sem itens -> CANCELADO, mantendo itens e valor_total (seção 3),
       só em contrato MENSAL: reduz à parte usada o item da obrigação encerrada em INV PREVISTO
       com data_prevista < D <= coberto_ate (6.2.2),
       abate do item o crédito informado sobre INV PREVISTO,
       os demais têm o valor_total recalculado
       cria um CM por INV original EMITIDO creditada, com data_prevista = max(D, hoje) (6.2.2; valida Σ CM <= INV original)
       cria INV novas, uma por vencimento e par codigo_tributacao_nacional + nbs (6.2.2)
       se o contrato foi estendido, cria as obrigações de continuação e as INV delas (6.2.4) e grava já o cronograma de cada uma:
         ratear(Σ das INV dela, pesos de data_inicio a data_fim); mês >= A em NORMAL, meses < A somados em um AJUSTE em A
       INV e CM: EMITIDO se data_prevista <= hoje, senão PREVISTO
  6. residuo = Σ documentos não cancelados do contrato (INV +, CM −), EMITIDO e PREVISTO
             − Σ cronograma mantido de obrigações não afetadas, inclusive as continuações criadas agora
             − Σ cronograma das afetadas com competencia < M, e AJUSTE delas em qualquer mês
             − parte_antiga
     excedente (só UPGRADE, DOWNGRADE e DESCONTO_FUTURO; P14)
             = min(0, max(residuo − Σ INV das obrigações de novasObrigacoes, sem as continuações, − Σ créditos da revisão, com CM ou abatidos))
  7. valor devido por obrigação e mês, a partir de M = parte_antiga da obrigação em M, mais o resíduo:
       CANCELAMENTO: rateado entre as obrigações encerradas (peso = valor_alocado; se todos zero, partes iguais),
                     inteiro em F, como catch-up
       FALHA_PASSADA: cada obrigação recebe o próprio crédito, negativo, em F, como catch-up
       USO: inteiro em M
       demais: excedente rateado entre as obrigações creditadas (peso = crédito de cada uma), em F, como catch-up;
               residuo − excedente rateado entre as obrigações destino (peso = preco_individual × pesos restantes / pesos do prazo todo)
               e, dentro de cada uma, pelos pesos por dia da 6.3;
               "restantes" e linhas = de max(D, data_inicio da obrigação) até data_fim
     gravação, por obrigação:
       mês >= A: 1 linha NORMAL por mês, sem o catch-up
       AJUSTE: UMA linha em F = Σ (devido − já reconhecido) dos meses de M até antes de A + catch-up; zero não grava
               ("já reconhecido" = só as linhas NORMAL das afetadas)
  8. confere: Σ documentos não cancelados = Σ cronograma não substituído. Se diferente, rollback
  9. grava lançamentos dos documentos emitidos; atualiza o contrato (6.2.3); publica auditoria
```

No passo 7, quando M >= A não há mês fechado a corrigir e o AJUSTE é só o catch-up; quando M < A, F = A. Por isso basta uma linha por obrigação e revisão, e `ux_cronograma_ajuste` nunca é violado. Rateios seguem a ordem de criação da obrigação (`created_at`, `id`), para o centavo cair sempre no mesmo lugar. A divisão entre obrigações não muda o total do contrato nem o lançamento por conta.

Exemplo com M < A: duas obrigações anuais à vista, de 120 e 60, canceladas a partir de 01/04 com abril e maio já fechados (A = 06/2027; já reconhecidos 50 e 25; devidos 30 e 15).

| Caso | Resíduo | Rateio 120 : 60 | AJUSTE em 06/2027 (devido − reconhecido + resíduo) | Conferência |
|---|---|---|---|---|
| Crédito proporcional, 90 + 45 | 45 − 45 = 0 | 0 · 0 | −20,00 · −10,00 | 75 − 30 = 45 = 180 − 135 |
| Reembolso total, 120 + 60 | 0 − 45 = −45 | −30,00 · −15,00 | −50,00 · −25,00 | 75 − 75 = 0 = 180 − 180 |

O `max(D, data_inicio)` importa quando o destino é uma linha que ainda vai começar, como uma continuação: sem ele, ela receberia receita antes do serviço e peso maior que o próprio preço. A continuação já tem o cronograma gravado no passo 5, então fica fora do excedente e do rateio da revisão que a cria. Exemplo: plano (a) mais um add-on de 90, de 01/04 a 31/12; upgrade em 01/04 com CM de 90, plano novo de 240 até 31/03/2028 e contrato estendido; a continuação do add-on custa 30. Resíduo = 240, excedente = 240 − 240 = **0**; somando a continuação daria um falso estorno de −30.

Para crédito por falha passada, todo o cronograma é mantido e o resíduo é o próprio crédito, negativo, lançado em cada obrigação creditada.

A **igualdade do passo 8** é o invariante central: ao fim de qualquer contrato, faturado líquido = reconhecido.

Limite conhecido: duas revisões no mesmo mês sobre uma obrigação que continua ativa (add-on com desconto) repartem aquele mês por média, não por trecho. O total não muda.

Outro limite: um AJUSTE não guarda a divisão por mês. Uma segunda revisão retroativa sobre obrigação que já nasceu retroativa pode, por isso, deslocar valor entre competências abertas. O total do contrato não muda.

**Crédito acima do saldo diferido (P14).** Contrato (a), 120 pagos e 30 reconhecidos até março: o diferido é 90. Downgrade em 01/04 com CM de 100 e plano novo de 45 pelos 9 meses restantes.

| Passo | Conta |
|---|---|
| Resíduo | (120 − 100 + 45) − 30 = 35 |
| Excedente | 35 − 45 = **−10**: o CM zera os 90 diferidos e passa 10 |
| Plano novo | 35 + 10 = 45, em 9 linhas de 5,00 |
| Receita em 04/2027 | 5,00 do plano novo − 10,00 de AJUSTE no plano antigo = **−5,00**; depois 5,00 por mês |
| Conferência | Faturado 120 − 100 + 45 = 65,00; reconhecido 30 − 10 + 45 = 65,00 |
| Cliente | Pagou 120 e deve 65: saldo credor de 55,00, a abater ou reembolsar |

| Variante | Efeito |
|---|---|
| Sem plano novo no cálculo (só o CM de 100) | Diferido 90 − 90 = 0 e receita −10,00: o preço do contrato cai a 20, igual ao reconhecido acumulado (30 − 10) |
| Aprovado em 10/03 para 01/04 (P15) | Março fecha com 10,00, intacto. O CM e a INV de 45 saem em 01/04 e o −10,00 cai em **abril**: o catch-up acompanha F, nunca a data da aprovação |
| Aprovado em 05/06, com abril e maio fechados | CM em junho. Junho = 5,00 − 20,00 (plano antigo de abril e maio) + 10,00 (plano novo de abril e maio) − 10,00 = −15,00. Total 65,00 |

O sistema não reembolsa nem abate sozinho: informa o saldo credor, e o tenant registra a baixa da próxima fatura ou devolve por fora (V16).

#### 6.2.1 Validações (ao solicitar e, de novo, ao aprovar)

| Regra | Resposta se falhar |
|---|---|
| Contrato `ATIVO`. `USO` e `CREDITO_SERVICO` também valem em `ENCERRADO` e `CANCELADO`, para a cobrança ou o crédito final. A `INICIAL` exige `RASCUNHO` | 409 |
| Nenhuma **outra** revisão pendente no contrato (D22). `USO` é exceção: é aceita e aplicada na hora | 409, com o id da pendente |
| `contrato.data_inicio <= dataEfetiva <= contrato.data_fim`. A `RENOVACAO` é exceção: começa em `data_fim + 1` | 400 |
| `dataEfetiva` não anterior à da última `UPGRADE`, `DOWNGRADE`, `CANCELAMENTO` ou `RENOVACAO` aplicada; não vale para `USO` e `CREDITO_SERVICO` | 409 |
| `USO` em contrato `CANCELADO`: `dataEfetiva` anterior à data efetiva do cancelamento, para faturar a última janela de consumo | 400 |
| Obrigações encerradas são do contrato, `LINEAR` e ainda ativas em `dataEfetiva`. É o que barra o segundo upgrade do mesmo plano. `DESCONTO_FUTURO` exige o mesmo das creditadas | 409 |
| Documento creditado é INV `EMITIDO` ou `PREVISTO`, do mesmo tenant e contrato, e tem item da `obrigacaoId` | 400 (404 se não for do tenant) |
| Desconto sobre INV `PREVISTO` <= valor do item depois da redução automática. INV que a própria revisão cancela não aceita desconto | 409, com o valor máximo |
| Σ créditos do pedido por INV e obrigação <= item da INV − itens de todos os CM não cancelados dela, **inclusive os ainda `PREVISTO`**. É o único teto do crédito (P14) | 409, com o valor máximo |
| `FALHA_PASSADA` e `USO` com `dataEfetiva` até hoje: a falha ou o consumo já aconteceu | 400 |
| `dataFim` de toda linha nova <= fim do contrato, já considerando `novaDataFimContrato` (P13). Vale na criação do contrato. A `RENOVACAO` é exceção: o fim dela é calculado e passa a ser o do contrato (7.1) | 400, com a orientação de estender o contrato |
| Produto de toda linha nova é do tenant, ativo, do tipo `SERVICO` e tem `codigoTributacaoNacional` (a coluna é `NOT NULL`) | 400, dizendo qual produto e o que falta no cadastro |
| `precoIndividual` > 0 em toda linha (é peso de rateio; zero em todas dividiria por zero). `preco` pode ser zero | 400 |
| `config_tenant` existe e está ativo (a FK de `contrato` depende dele). Vale já na criação | 409, orientando a configurar em `PUT /receita/config` |
| `dataInicio` do contrato >= `competencia_inicial`: contrato em andamento entra pela implantação (seção 12), senão a receita antiga cairia toda no primeiro mês | 400 |
| `competencia_inicial` não muda depois do primeiro contrato ativado | 409 em `PUT /receita/config` |

Não há reserva de saldo para pedidos pendentes: só existe uma pendente por contrato e os créditos só alcançam INV do próprio contrato.

**Upgrade agendado (P16):** depois de aplicado um upgrade com data futura, cancelar ou trocar de plano só vale a partir da data dele. Cancelar com data anterior, desfazendo o upgrade, fica para depois do MVP; a mensagem do 409 informa a primeira data aceita.

**Total final em destaque (P14).** O crédito é sempre bruto e o plano novo sai em INV separada, no mesmo contrato e na mesma revisão. Para ninguém digitar o saldo final no lugar do crédito, a simulação e a tela do aprovador mostram a conta inteira, com o total em destaque: total atual − créditos − faturas não emitidas canceladas ou reduzidas + novas faturas = total final. Exemplo: 120 − 100 − 0 + 20 = **40**, igual ao reconhecido (30 − 10 + 20).

A simulação alerta, sem impedir: INV já emitida, com vencimento a partir de D, de obrigação encerrada e sem crédito, ou INV `A_VISTA` ainda não emitida que cobre D e segue cheia (risco de cobrar os dois planos ou serviço que não será prestado), com o valor não usado como sugestão de desconto; obrigação que termina antes do contrato e por isso não renova; serviço prestado e não faturado, com o valor a lançar como `USO`; crédito acima do saldo diferido, com o valor do estorno de receita e o mês em que ele cai; saldo credor do cliente; linhas prolongadas pela extensão do contrato, com o preço.

#### 6.2.2 Documentos criados pela revisão

| Tema | Regra |
|---|---|
| CM: status e datas (P15) | Nasce com `data_prevista = max(D, hoje)`. D passada ou hoje: `EMITIDO` na aplicação, com `data_emissao = hoje`. D futura: `PREVISTO`, e o **mesmo job diário das faturas** o emite nessa data; só então recebe número, lançamento e entra na fila da NFS-e. Sem job nem status novo |
| CM ainda `PREVISTO` e o cronograma | O cronograma é recalculado já na aprovação e o resíduo conta o CM `PREVISTO`, como já conta as faturas `PREVISTO`. O invariante do passo 8 vale desde a aprovação; receita anterior a D não muda |
| CM `PREVISTO` e revisão posterior | O CM é **mantido** e emitido na sua data. Já abate o saldo creditável da INV, então não há crédito em dobro. Se o CM veio de troca de plano ou cancelamento, nenhuma troca posterior pode ter data anterior à dele (6.2.1); se veio de `CREDITO_SERVICO`, pode, e o CM continua valendo. Se a revisão posterior cancelar o plano novo, só as INV `PREVISTO` deste são canceladas |
| Competência do lançamento de INV e CM | `max(mês de data_emissao, A)`. O job só fecha meses anteriores ao corrente, então o mês de hoje está sempre aberto; por isso o CM futuro também nunca cai em competência fechada. Se o job atrasar, vale o dia em que rodar |
| CM sobre INV `NAO_APLICAVEL` | Fica `NAO_APLICAVEL`, conferido ao criar e de novo ao emitir: não há nota do módulo a cancelar. A tela avisa que a nota emitida por fora precisa ser ajustada por fora |
| INV nova, contrato `A_VISTA` | Uma parcela, com vencimento em D |
| INV nova, contrato `MENSAL` | Uma parcela por mês de vigência da obrigação: vencimentos em `data_inicio + k meses`, enquanto `<= data_fim`, sempre contados do início (dia 31 cai no último dia do mês). O valor é dividido por `ratear` com pesos iguais; parcela zero não gera item |
| Agrupamento | Parcelas com o mesmo vencimento e o mesmo par fiscal ficam na mesma INV |
| Valor zero | Obrigação com `preco` zero (ou parcela zero) não gera item, em qualquer periodicidade; documento sem item não é criado. Ela ainda recebe receita pelo rateio |
| `coberto_ate` do item | `MENSAL`: véspera do vencimento seguinte da mesma obrigação; na última parcela, `data_fim`. `A_VISTA`: `data_fim` da obrigação. `USO`: `dataEfetiva`. CM: data efetiva da revisão |
| INV `PREVISTO` que cobre D | `MENSAL`: reduzida sozinha à parte usada, sem CM. `A_VISTA`: **mantém o valor cheio**, salvo desconto informado (abaixo) |
| `USO` | Uma INV `EMITIDO` hoje, pelo valor cheio, sem parcelar |

Vale também para a ativação e a renovação. Um add-on no meio do ciclo mensal vence no próprio dia, em fatura separada; alinhar vencimentos fica fora do MVP.

Exemplo: contrato `MENSAL` de 10 por mês; upgrade em 16/04 com crédito de 5 sobre a fatura de abril e plano novo de 240 até 31/12, pedido em 20/04 e aprovado em 05/05, com abril já fechado.

| Momento | Efeito |
|---|---|
| Enquanto pendente | A fatura de 01/05 do plano antigo fica retida (seção 7); abril fecha com 10,00 |
| Ao aprovar, documentos | As faturas antigas de 01/05 em diante são canceladas; CM de 5,00 e a INV de 16/04 são emitidas em 05/05. São nove parcelas novas, de 16/04 a 16/12: 26,67 · 26,66 · 26,67, três vezes |
| Ao aprovar, receita | AJUSTE em maio: −5,00 no plano antigo e +14,12 no novo; de maio a dezembro, 225,88 |
| Conferência | Faturado: 40 − 5 + 240 = 275,00. Reconhecido: 30 + 10 + 9,12 + 225,88 = 275,00 |

**Fatura ainda não emitida que cobre a data efetiva.** Quando a troca ou o cancelamento vale no meio do período de uma INV `PREVISTO`, não há CM a gerar. No `MENSAL`, a própria fatura diminui; no `A_VISTA`, só com desconto informado.

| Redução automática (`MENSAL`) | Regra |
|---|---|
| Valor | `item × pesos por dia de data_prevista a D − 1 ÷ pesos de data_prevista a coberto_ate` (6.3, HALF_UP). Só o item da obrigação encerrada; `valor_total` é recalculado e `coberto_ate` passa a D − 1. Item que zerar é removido; se era o único, a INV vira `CANCELADO` com os valores originais |
| Nota fiscal | Sai uma vez só, já com o valor reduzido |
| Resíduo | O passo 6 usa o valor reduzido. A parte não usada sai do faturado e não sobra para diluir no plano novo nem para reconhecer no cancelamento |
| Aprovação | A redução entra na conta de "paga menos" (6.2.5): exige aprovação se as faturas novas não a compensarem |
| Pendente | A fatura fica retida até a decisão (seção 7); senão sairia cheia, e o valor dependeria do dia da aprovação |

Exemplo: `MENSAL` de 10; upgrade registrado em 10/03, valendo em 16/04, com plano novo de 240 até 31/12.

| Item | Valor |
|---|---|
| Fatura de 01/04, ainda não emitida | 10,00 × 15 ÷ 30 = **5,00** |
| Faturas de 01/05 a 01/12 | Canceladas |
| Resíduo | (30 + 5 + 240) − 30 − 5 da parte antiga de abril = 240 |
| Receita de abril | 5,00 + 14,12 = 19,12; depois 28,23 e 28,24 alternados |
| Conferência | Faturado = reconhecido = 275,00. É o mesmo total de emitir a fatura de 10,00 e creditar 5,00 |
| Se fosse cancelamento em 16/04 | Fatura de 5,00, resíduo zero, receita de abril 5,00, total 35,00 |

**Cobrança `A_VISTA` ainda não emitida.** Ocorre quando a fatura única ainda não venceu, por exemplo um plano novo agendado para data futura. Ela **não diminui sozinha**, igual à fatura já emitida.

| Tema | Regra |
|---|---|
| Como dar o desconto | `creditos[]` apontando para a INV `PREVISTO`, em `UPGRADE`, `DOWNGRADE`, `CANCELAMENTO` ou `CREDITO_SERVICO`. Sempre exige `motivo` e aprovação. Vale também para parcela `MENSAL` não emitida |
| Efeito no documento | Abate o item e o `valor_total`; item zerado sai; se era o único, a INV vira `CANCELADO` com os valores originais. Não há CM e a nota sai uma vez só, com o valor final |
| Enquanto o pedido está pendente | A INV com desconto informado fica retida (seção 7). Sem desconto, a `A_VISTA` que vence antes de D sai normalmente, cheia. Se, por qualquer motivo, a INV já estiver `EMITIDO` ao aplicar, gera CM; total e receita são os mesmos |
| Efeito no resíduo | Igual ao do CM: diminui pelo valor do desconto. Sem desconto, o não usado fica no resíduo: vira receita em F no cancelamento ("sem reembolso", 6.1) ou dilui no plano novo na troca |
| Renovação | `obrigacao.preco` não muda: o desconto não passa para o próximo período |
| INV com vencimento igual ou posterior a D | Continua cancelada pelo passo 5, também no `A_VISTA`: nada do período dela será prestado |
| Outras periodicidades | Não existem (seção 3). Se forem criadas, as recorrentes seguem a regra do `MENSAL` |

Exemplo: contrato (a) com upgrade para o plano de 240 a partir de 01/04, já aplicado; em seguida, cancelamento a partir de 16/06, com a INV de 240 ainda não emitida. Usado: 240 × 2,5 ÷ 9 = 66,67.

| Desconto informado | INV de 01/04 | Resíduo | Receita de abril, maio e junho | Total do contrato |
|---|---|---|---|---|
| Nenhum | 240,00 | 173,33 | 26,67 · 26,66 · 186,67 | 270,00 |
| 100,00 | 140,00 | 73,33 | 26,67 · 26,66 · 86,67 | 170,00 |
| 173,33 (todo o não usado) | 66,67 | 0,00 | 26,67 · 26,66 · 13,34 | 96,67 |

#### 6.2.3 Status e fim do contrato

| Transição | Quando |
|---|---|
| `RASCUNHO` → `ATIVO` | Ativação (revisão 0) |
| `ATIVO` → `CANCELADO` | Ao aplicar um `CANCELAMENTO` que não deixa nenhuma `LINEAR` ativa. É imediato, mesmo com D futuro: as faturas e o cronograma anteriores a D seguem normalmente, porque emissão e fechamento não olham o status do contrato |
| `ATIVO` → `ENCERRADO` | Rotina diária: `data_fim < hoje`, sem renovação automática e sem pendente (7.1) |

Enquanto restar `LINEAR` ativa, toda revisão grava `contrato.data_fim` = maior `data_fim` entre elas. Se não restar, `data_fim` não muda.

#### 6.2.4 Extensão do contrato (P13)

Com `novaDataFimContrato`, na mesma revisão:

| Tema | Regra |
|---|---|
| Quem é prolongado | Toda `LINEAR` ativa, não encerrada pela revisão, que termina no fim **antigo** do contrato. Linha que já terminava antes é temporária e não é prolongada |
| Como | Nova obrigação de continuação (`continua_de_id`), do fim antigo + 1 dia até o fim novo. A linha original, o cronograma e as faturas dela não mudam |
| Preço | Mesmo valor mensal: `preco × pesos da extensão ÷ pesos do prazo da linha` (6.3), também em `preco_individual`; `valor_alocado` = `preco`. INV novas conforme a periodicidade (6.2.2) |
| Datas de faturamento | Próprias, contadas do início da continuação, nunca da aprovação. `MENSAL`: uma parcela por mês, cada uma emitida no seu vencimento. `A_VISTA` (cobrança antecipada): uma parcela, no primeiro dia da continuação |
| Encerramento | Encerrar a linha original encerra as continuações |
| Renovação | Todas as linhas permanentes passam a terminar no fim novo, então a cópia da 7.1 pega o plano principal, sem flag nem renovação por linha |

Exemplo: plano de 120 até 31/12/2027 e add-on até 31/03/2028, com o contrato estendido para 31/03/2028. O plano ganha uma continuação de 120 × 3 ÷ 12 = 30,00, de 01/01 a 31/03/2028. Se `MENSAL`, saem três faturas de 10,00, em 01/01, 01/02 e 01/03/2028; se `A_VISTA`, uma de 30,00 em 01/01/2028. Na renovação de 12 meses, plano = 30 × 12 ÷ 3 = 120,00.

Estender o contrato, portanto, **cobra também o plano principal** pelo período a mais; a simulação mostra esse valor antes de confirmar.

#### 6.2.5 Quando a revisão exige aprovação (P06)

Decidido em `solicitar`, com o cálculo já feito. Basta uma condição:

| # | Condição | Observação |
|---|---|---|
| 1 | Tipo `CANCELAMENTO` ou `CREDITO_SERVICO` | Sempre |
| 2 | `creditos` preenchido | Com CM ou como desconto em INV não emitida, mesmo que o plano novo custe mais. É o caso do exemplo (b) |
| 3 | `variação < 0`: o cliente passa a pagar menos | Pega a redução automática e a troca por plano mais barato, sem CM |
| 4 | `contrato.data_fim` fica menor do que era | Encurtar o contrato sempre exige, mesmo pagando mais por mês |

```
total    = Σ INV − Σ CM do contrato, EMITIDO e PREVISTO, sem os CANCELADO
variação = total depois − total antes,
           contando de cada obrigação nova só a parte até o fim ANTIGO do contrato
           (preco × pesos de D até esse fim ÷ pesos do prazo dela, 6.3) e nenhuma linha de continuação
```

O corte no fim antigo evita que um prazo maior esconda um preço menor. A troca que reduz uma fatura e soma outra maior tem variação positiva e **não** exige aprovação: vale o saldo da revisão, não cada fatura. Variação zero também não exige.

Exemplos com `MENSAL` de 10 e troca registrada em 10/03, valendo em 16/04 (a fatura de abril cai para 5,00 e as seguintes são canceladas: 120 → 35):

| Plano novo | Total depois | Variação | Aprovação |
|---|---|---|---|
| 240 até 31/12 | 275,00 | +155,00 | Não |
| 45 até 31/12 | 80,00 | −40,00 | Sim |
| 102,50 até 31/12/2028 (5 por mês), com o contrato estendido | 137,50 | 35 + 42,50 − 120 = −42,50 | Sim, embora o total suba |

`INICIAL`, `RENOVACAO`, `USO` e `ADD_ON` nunca caem na regra. A condição é avaliada só ao solicitar; uma revisão pendente não deixa de precisar de aprovação depois.

### 6.3 Arredondamento (D08)

```
peso(mês) = dias cobertos × (377580 / dias do mês)     # inteiro exato: 377580 = mmc(28, 29, 30, 31)
```

```
ratear(valor, pesos[]):            # trabalha com |valor| e repõe o sinal no fim
  acumulado(k) = round(valor × Σ pesos[1..k] / Σ pesos, 2, HALF_UP)
  parcela(k)   = acumulado(k) − acumulado(k−1)
```

| Caso | Parcelas | Soma |
|---|---|---|
| 100,00 em 12 meses | 8,33 · 8,34 · 8,33 · 8,33 · 8,34 · 8,33 · 8,33 · 8,34 · 8,33 · 8,33 · 8,34 · 8,33 | 100,00 |
| 120,00 de 15/01/2027 a 14/01/2028 (17 e 14 dias de 31 nas pontas) | 5,48 · onze de 10,00 · 4,52 | 120,00 |
| Pacote de 1.000,00, preços individuais 900 e 300 | 750,00 · 250,00 | 1.000,00 |

Cada parcela difere no máximo 1 centavo da outra entre meses cheios, e o erro acumulado nunca passa de meio centavo.

O pro rata vale só para a **receita**. O faturamento `MENSAL` é em parcelas iguais, uma por mês de vigência, no dia do início da obrigação (6.2.2).

### 6.4 Premissas dos exemplos

| Premissa | Valor |
|---|---|
| Vigência | 01/01/2027 a 31/12/2027. Começa no dia 1 e termina no último dia, logo o pro rata não altera (a) nem (c) |
| Valores | Já sem tributos por fora (D17); preço contratado = preço de venda individual |
| "Mês 4" | A revisão vale a partir de 01/04/2027, com janeiro a março já fechados |
| RD | Receita Diferida = faturado acumulado − reconhecido acumulado |
| A reconhecer | Linhas PREVISTO restantes, **na visão daquela data** |
| Conferência | Números gerados por script com a 6.2 e a 6.3. O invariante do passo 8 também foi conferido em 20.000 casos aleatórios, com datas no meio do mês, prazos alterados, cancelamentos e revisões retroativas. Na v9 a bateria foi refeita em Python com o algoritmo novo: 20.000 contratos e 43.550 revisões, das quais 8.217 com excedente da P14, 13.062 com CM futuro, 9.232 com uma `USO` aplicada antes e 13.093 aprovadas dias depois do pedido, com 65.735 faturas retidas; 5.049 faturas `MENSAL` reduzidas, 89.395 créditos ou descontos, 8.831 continuações e 8.401 linhas renovadas. Conferiu o invariante, os meses anteriores a F intactos, a unicidade das linhas NORMAL, nenhuma receita antes do início da linha, a `USO` sem efeito na outra revisão e a aprovação tardia com o mesmo total do pedido. **Não cobriu** a regra de aprovação (só os exemplos da 6.2.5), o add-on com desconto nem o código real |

### 6.5 Exemplo (a): anual de 120 à vista

| Competência | Faturado | Fat. acum. | Reconhecido | Rec. acum. | Saldo RD | A reconhecer |
|---|---|---|---|---|---|---|
| 01/2027 | 120,00 | 120,00 | 10,00 | 10,00 | 110,00 | 110,00 |
| 02/2027 | 0,00 | 120,00 | 10,00 | 20,00 | 100,00 | 100,00 |
| 03/2027 | 0,00 | 120,00 | 10,00 | 30,00 | 90,00 | 90,00 |
| 04/2027 | 0,00 | 120,00 | 10,00 | 40,00 | 80,00 | 80,00 |
| 05/2027 | 0,00 | 120,00 | 10,00 | 50,00 | 70,00 | 70,00 |
| 06/2027 | 0,00 | 120,00 | 10,00 | 60,00 | 60,00 | 60,00 |
| 07/2027 | 0,00 | 120,00 | 10,00 | 70,00 | 50,00 | 50,00 |
| 08/2027 | 0,00 | 120,00 | 10,00 | 80,00 | 40,00 | 40,00 |
| 09/2027 | 0,00 | 120,00 | 10,00 | 90,00 | 30,00 | 30,00 |
| 10/2027 | 0,00 | 120,00 | 10,00 | 100,00 | 20,00 | 20,00 |
| 11/2027 | 0,00 | 120,00 | 10,00 | 110,00 | 10,00 | 10,00 |
| 12/2027 | 0,00 | 120,00 | 10,00 | 120,00 | 0,00 | 0,00 |

| Lançamento | Débito | Crédito | Valor |
|---|---|---|---|
| Emissão da fatura (01/2027) | Clientes | Receita Diferida | 120,00 |
| Cada fechamento mensal | Receita Diferida | Receita | 10,00 |

### 6.6 Exemplo (b): upgrade no mês 4, crédito de 90 + nova obrigação de 240

Tratamento: item 21(a), prospectivo. Padrão do produto: **o fim original, 31/12/2027, é mantido** (P04). Os 240 são o preço dos 9 meses restantes. Como tem crédito, a revisão fica `PENDENTE_APROVACAO` e os valores abaixo só valem depois de aprovada (P06).

Resíduo = (120 − 90 + 240) − 30 já reconhecidos = **240**, em 9 meses: 26,67 · 26,66 · 26,67, três vezes.

| Competência | Faturado | Fat. acum. | Reconhecido | Rec. acum. | Saldo RD | A reconhecer |
|---|---|---|---|---|---|---|
| 01/2027 | 120,00 | 120,00 | 10,00 | 10,00 | 110,00 | 110,00 |
| 02/2027 | 0,00 | 120,00 | 10,00 | 20,00 | 100,00 | 100,00 |
| 03/2027 | 0,00 | 120,00 | 10,00 | 30,00 | 90,00 | 90,00 |
| **04/2027** | **−90,00 + 240,00** | 270,00 | 26,67 | 56,67 | 213,33 | 213,33 |
| 05/2027 | 0,00 | 270,00 | 26,66 | 83,33 | 186,67 | 186,67 |
| 06/2027 | 0,00 | 270,00 | 26,67 | 110,00 | 160,00 | 160,00 |
| 07/2027 | 0,00 | 270,00 | 26,67 | 136,67 | 133,33 | 133,33 |
| 08/2027 | 0,00 | 270,00 | 26,66 | 163,33 | 106,67 | 106,67 |
| 09/2027 | 0,00 | 270,00 | 26,67 | 190,00 | 80,00 | 80,00 |
| 10/2027 | 0,00 | 270,00 | 26,67 | 216,67 | 53,33 | 53,33 |
| 11/2027 | 0,00 | 270,00 | 26,66 | 243,33 | 26,67 | 26,67 |
| 12/2027 | 0,00 | 270,00 | 26,67 | 270,00 | 0,00 | 0,00 |

| Lançamento em 04/2027 | Débito | Crédito | Valor |
|---|---|---|---|
| CM referenciando a fatura de 120 | Receita Diferida | Clientes | 90,00 |
| Nova INV | Clientes | Receita Diferida | 240,00 |
| Fechamento de 04/2027 | Receita Diferida | Receita | 26,67 |

| Conferência | Valor |
|---|---|
| Faturado líquido: 120 − 90 + 240 | 270,00 |
| Reconhecido: 30 + 240 | 270,00 |
| Cliente ainda paga, se quitou os 120: 240 − 90 | 150,00 |
| NFS-e: a nota de 120 é **substituída por uma de 30**; a nova INV gera outra nota, de 240 (9.2) | 30 + 240 = 270,00 |

| Variante | Resultado | Total |
|---|---|---|
| Prazo alterado na revisão: 12 meses novos, até 31/03/2028, com `novaDataFimContrato` | 20,00 por mês de 04/2027 a 03/2028 | 30 + 240 = 270,00 |
| Upgrade em 16/04, fim mantido, crédito de 85 (120 − 35 usados) | Abril = 5,00 do plano antigo + 14,12 do novo = 19,12; depois 28,23 e 28,24 alternados até dezembro | 120 − 85 + 240 = 275,00 |
| O mesmo, com abril e maio já fechados | Abril e maio ficam em 10,00; junho = 55,59, sendo 28,24 do mês e 27,35 de AJUSTE | 275,00 |

### 6.7 Exemplo (c): cancelamento com reembolso total no mês 4

Tratamento: catch-up acumulado. O reembolso inclui serviço já prestado, então o preço da transação cai a zero e os 30 reconhecidos são estornados **em abril**, sem tocar em janeiro a março.

Resíduo = (120 − 120) − 30 = **−30**, em uma linha AJUSTE em 04/2027.

| Competência | Faturado | Fat. acum. | Reconhecido | Rec. acum. | Saldo RD | A reconhecer |
|---|---|---|---|---|---|---|
| 01/2027 | 120,00 | 120,00 | 10,00 | 10,00 | 110,00 | 110,00 |
| 02/2027 | 0,00 | 120,00 | 10,00 | 20,00 | 100,00 | 100,00 |
| 03/2027 | 0,00 | 120,00 | 10,00 | 30,00 | 90,00 | 90,00 |
| **04/2027** | **−120,00** | 0,00 | **−30,00** | 0,00 | 0,00 | 0,00 |

| Lançamento em 04/2027 | Débito | Crédito | Valor | Saldo RD |
|---|---|---|---|---|
| CM total | Receita Diferida | Clientes | 120,00 | 90 − 120 = −30 |
| AJUSTE no fechamento | Receita | Receita Diferida | 30,00 | −30 + 30 = 0 |

Se o cliente já pagou, Clientes fica credor em 120: é um **passivo de reembolso**. A resposta da API informa valor a reembolsar de 120,00; o pagamento (Clientes × Caixa) é do contas a pagar, fora deste módulo (V16).

| Variante no mesmo mês | CM | Resíduo | Receita em 04/2027 | Total reconhecido |
|---|---|---|---|---|
| Reembolso total | 120,00 | −30,00 | −30,00 | 0,00 |
| Reembolso proporcional | 90,00 | 0,00 | 0,00 | 30,00 |
| Sem reembolso, encerramento imediato | 0,00 | 90,00 | 90,00 | 120,00 |

---

## 7. Jobs

| Rotina | Frequência | O que faz | Idempotência |
|---|---|---|---|
| Expiração de pendências (P12) | Diária, antes da renovação | Revisão `PENDENTE_APROVACAO` criada há mais de 15 dias vira `REJEITADA`, com `SYSTEM_ACTOR_ID` e motivo "expirada". **`CANCELAMENTO` nunca expira** | Transição de status, com a trava do tenant |
| Renovação e encerramento (P07) | Diária, antes da emissão | Cria a revisão `RENOVACAO` dos contratos vencidos com `renovacao_meses`; os demais vencidos viram `ENCERRADO` (seção 7.1) | `idempotency_key` = `RENOVACAO:{contratoId}:{data_fim}` |
| Emissão | Diária | INV e CM `PREVISTO` com `data_prevista <= hoje` viram `EMITIDO`, recebem número e lançam (INV: D Clientes / C RD; CM: o inverso). **Retém** as faturas que uma revisão pendente pode cancelar (abaixo) | Transição de status + UNIQUE em `lancamento.documento_id` |
| Fechamento | Mensal, dia 1, com reexecução diária se ficou algo pendente | Fecha em ordem toda competência aberta anterior ao mês corrente | UNIQUE em `lancamento.cronograma_id` + PK de `fechamento` |
| NFS-e (Sprint 5) | A cada minuto | Emissão: só `tipo = 'INV'` em `NAO_SOLICITADA`. Conferência: INV `SOLICITADA` parada. CM: pede e confere o cancelamento ou a substituição da nota vigente da INV original; nunca vira nota avulsa (seção 9.2, N5, P05) | `Idempotency-Key` = `documentoId` + `tentativa` |

A emissão é diária, e não mensal, porque a NFS-e sai na data da fatura (requisito 6). O lançamento de faturamento acontece junto. O job mensal cuida do reconhecimento.

**Retenção enquanto há pendente (P11).** Ao gravar a pendente, `solicitar` marca `retido_por_id` nas INV `PREVISTO` que o cálculo do pedido **cancela ou altera**, e só nelas. A rotina de emissão pula as marcadas enquanto a revisão estiver pendente; decidida a revisão, a marca perde o efeito e não precisa ser limpa:

```sql
AND NOT EXISTS (SELECT 1 FROM receita.revisao r
                 WHERE r.tenant_id = d.tenant_id AND r.id = d.retido_por_id
                   AND r.status = 'PENDENTE_APROVACAO')
```

| Fatura não emitida | Retida? |
|---|---|
| Com item de obrigação encerrada e vencimento em D ou depois | Sim |
| `MENSAL`, vence antes de D mas cobre D | Sim: será reduzida |
| `A_VISTA`, vence antes de D | Só com desconto informado sobre ela, em qualquer tipo de revisão |
| Só de obrigações que a revisão não atinge | Não. No cancelamento total, todas são atingidas |

A lista não muda durante a espera, porque nenhuma outra revisão além de `USO` é aceita (D22). Fatura com itens atingidos e não atingidos é retida inteira.

| Desfecho | O que acontece com as faturas retidas |
|---|---|
| Aprovada | O passo 5 da 6.2 cancela ou reduz as do plano antigo; a reduzida já vencida sai na próxima execução; as novas já vencidas saem na hora |
| Reprovada, desistida ou expirada | Saem na próxima execução diária, com `data_emissao` do dia |

CM nunca é retido: ele vem de revisão já aprovada (P15). `USO` não passa pela rotina: a fatura sai ao registrar, mesmo com pendência; por isso não há flag de bloqueio por tipo. O fechamento mensal não espera a pendência: se um mês fechar, a aprovação corrige por AJUSTE. Exemplo: `MENSAL`, cancelamento a partir de 01/04 pedido em 25/03 e aprovado em 05/04. A fatura de 01/04 fica retida e é cancelada na aprovação, sem cobrança indevida.

**Cancelamento parado (P12).** Como não expira, a retenção também não tem prazo, e o contrato não renova nem aceita outra revisão além de `USO` (D22) até alguém decidir:

| Efeito | Tratamento |
|---|---|
| Ninguém decide | Alerta fixo na tela a partir de 5 dias parado, com dias, faturas e valor retidos. Saídas: aprovar, reprovar ou o autor desistir |
| Consumo no período | Faturado normalmente por `USO`, antes e depois da aprovação, neste caso só o consumo anterior à data efetiva (6.2.1). A `USO` não altera a pendente: tem obrigação, fatura e receita próprias, que entram e saem do resíduo pelo mesmo valor |
| Aprovado tarde | Correto: `dataEfetiva` continua a do pedido, as retidas são canceladas e o reconhecido a mais é estornado por AJUSTE na competência aberta |
| Reprovado ou desistido tarde | **Todas as faturas retidas saem juntas** no dia seguinte, com `data_emissao` do dia, cada uma com a sua NFS-e. No MVP a confirmação mostra quantidade e valor; consolidar ou escalonar fica na seção 13. **PENDENTE:** com o contador, a competência da NFS-e de mês já passado |

```sql
-- por tenant, em uma transação; :c = primeira competência aberta e :c < mês corrente
SELECT 1 FROM receita.config_tenant WHERE tenant_id = :t FOR UPDATE;

INSERT INTO receita.lancamento (tenant_id, contrato_id, competencia, conta_debito, conta_credito, valor, cronograma_id)
SELECT tenant_id, contrato_id, competencia,
       CASE WHEN valor > 0 THEN 'RECEITA_DIFERIDA' ELSE 'RECEITA' END,
       CASE WHEN valor > 0 THEN 'RECEITA' ELSE 'RECEITA_DIFERIDA' END,
       ABS(valor), id
  FROM receita.cronograma
 WHERE tenant_id = :t AND competencia = :c AND status = 'PREVISTO' AND valor <> 0
ON CONFLICT (tenant_id, cronograma_id) DO NOTHING;

WITH r AS (
  UPDATE receita.cronograma SET status = 'RECONHECIDO', updated_at = now()
   WHERE tenant_id = :t AND competencia = :c AND status = 'PREVISTO'
  RETURNING valor)
INSERT INTO receita.fechamento (tenant_id, competencia, qtd_linhas, valor_reconhecido)
SELECT :t, :c, COUNT(*), COALESCE(SUM(valor), 0) FROM r;
```

| Tema | Regra |
|---|---|
| Falha em um tenant | Loga, segue para o próximo e tenta de novo na reexecução diária |
| Agendamento | O operacoes não tem `@EnableScheduling`: habilitar no Sprint 2 (A01) |
| Várias instâncias | A trava da linha do tenant já protege. O lock distribuído é do billing e o operacoes não tem Redis: dispensado (V20) |
| Memória | Nada é carregado no heap; o job itera apenas IDs de tenant |
| Contexto de tenant | Sem requisição HTTP o filtro automático fica **desligado**: todo SQL e repositório do job recebe `tenant_id` explícito (V02) |
| Usuário | `Constants.SYSTEM_ACTOR_ID` na auditoria e no `X-User-Id` das chamadas internas; com valor nulo os clients falham (A01, V17) |
| Fuso | `America/Sao_Paulo` para "hoje" e "mês corrente" |

### 7.1 Renovação automática

| Tema | Regra |
|---|---|
| Opção | Por contrato: `renovacao_meses` preenchido renova por esse prazo; nulo não renova. Padrão nulo |
| Quando | Contrato `ATIVO` com `data_fim < hoje`. Se a rotina falhar um dia, recupera no seguinte, com a data efetiva correta |
| Não renova | Se houver revisão `PENDENTE_APROVACAO` (senão renovaria o plano antigo). Decidida ou expirada, renova na próxima execução. Nos tipos que expiram (P12), o atraso máximo é de 15 dias. Com `CANCELAMENTO` pendente não há limite: se for reprovado, a rotina renova período a período, na mesma execução, até `data_fim >= hoje`, e as parcelas vencidas saem juntas |
| Encerramento | Contrato `ATIVO` com `data_fim < hoje`, `renovacao_meses` nulo e sem pendente vira `ENCERRADO`. O mesmo vale se não houver nenhuma `LINEAR` a copiar |
| Obrigações | Copia as LINEAR não encerradas que terminam em `contrato.data_fim`. Nenhuma linha passa do fim do contrato e a extensão prolonga as permanentes (P13, 6.2.4), então o plano principal nunca fica para trás; linha que termina antes é temporária e não renova. Início = fim anterior + 1 dia; fim = início + `renovacao_meses` − 1 dia, que passa a ser o fim do contrato. `preco_individual` segue a mesma conta do preço e `valor_alocado` = `preco`. USO não é copiada |
| Preço | Mesmo valor por dia de serviço: `preco × pesos do novo período ÷ pesos do prazo anterior` (6.3). Exemplo (b): 240 × 12 ÷ 9 = 320,00 para 2028. Com início no meio do mês, 240 de 16/04 a 31/12: 240 × 12 ÷ 8,5 = 338,82. Reajuste fora do MVP |
| Cronograma e faturas | Nenhuma linha antiga muda; entram linhas e faturas do novo período, na mesma `periodicidade`. `contrato.data_fim` avança |
| Aviso | Na tela: contratos que renovam nos próximos 30 dias, com data e preço previsto. E-mail: fora do MVP |
| Aprovação | Não exige (P06) |

---

## 8. Relatórios

| Coluna | Fonte |
|---|---|
| Faturado | `lancamento` com `documento_id`: Clientes a débito (+), a crédito (−) |
| Reconhecido | `lancamento` com `cronograma_id`: Receita a crédito (+), a débito (−) |
| A reconhecer | `cronograma` PREVISTO, por competência futura (inclui o que ainda não foi faturado) |
| Saldo RD | Faturado acumulado − reconhecido acumulado. Negativo = ativo de contrato (D16) |

```sql
SELECT contrato_id, competencia,
       SUM(CASE WHEN conta_debito = 'CLIENTES' THEN valor WHEN conta_credito = 'CLIENTES' THEN -valor ELSE 0 END) AS faturado,
       SUM(CASE WHEN conta_credito = 'RECEITA' THEN valor WHEN conta_debito  = 'RECEITA'  THEN -valor ELSE 0 END) AS reconhecido
  FROM receita.lancamento
 WHERE tenant_id = :t AND competencia BETWEEN :de AND :ate
 GROUP BY contrato_id, competencia;
```

| Item | Regra |
|---|---|
| A reconhecer × Saldo RD | São iguais só quando tudo foi faturado à vista. Em cobrança mensal, "a reconhecer" é maior |
| DRE | Usa **apenas** "reconhecido". Não existe DRE real nem contabilidade no código (V14); quando houver, lê daqui, nunca da NFS-e |
| Escopo | Só receita de contrato. Serviço faturado por pedido **não aparece**; a tela precisa dizer isso (A06, P10) |
| Tela | Uma no portal do tenant: lista de contratos, detalhe com cronograma e relatório. Padrão `jb-*`/PrimeNG, ação indisponível escondida, sem novo `<p-toast>` (V21) |
| Pendências de aprovação | Aba na mesma tela, com contador, dias parados e dias restantes: lista, detalhe com simulação, **total final do contrato em destaque**, variação, motivo da exigência e faturas retidas, e as ações aprovar, reprovar (com motivo) e desistir, conforme a permissão. Destaca as que expiram em até 5 dias. Cancelamento parado há mais de 5 dias gera alerta fixo no topo da tela do módulo e no detalhe do contrato (P12) |
| CM agendado | O detalhe do contrato mostra o CM `PREVISTO` com a data em que será emitido (P15) |

---

## 9. Integrações

### 9.1 Billing

| Tema | Proposta | Modo |
|---|---|---|
| Integração | **Nenhuma no MVP.** O billing só cobra os tenants do SYAX (V05) e não muda | n/a |
| Cobrança dos clientes do tenant | O tenant cobra por fora e registra a baixa | Manual |
| Pagamento × receita | Pagamento nunca reconhece receita; só atualiza `valor_pago` | Manual (V16) |
| Receita do próprio SYAX (P01) | SYAX cadastrado como tenant comum, com lançamento pelas telas do módulo | Manual |

### 9.2 Fiscal e NFS-e

Mesmo caminho do faturamento de pedidos. O emissor não conhece o fiscal-service nem o cadastro; quem chama envia tudo pronto (V15, V22).

| Passo | O que acontece | Modo |
|---|---|---|
| 1. Emissão da INV | Transação grava documento, lançamento e `nfse_status = NAO_SOLICITADA` | Local |
| 2a. Cadastro | Rotina busca os dados que o pedido da nota exige: emitente (estabelecimento), destinatário (cliente) e produto | REST |
| 2b. ISS | Rotina obtém o ISS do item no fiscal-service por um **método novo** do client, que não depende de `domain/vendas` (o atual recebe `PedidoItem`) | REST |
| 3. Pedido da nota | `POST /emissao/documentos/nfse`, valor **cheio**, `Idempotency-Key` = `documentoId` + `tentativa`. Recebe 202, guarda `documento_fiscal_id` e marca `SOLICITADA` | REST assíncrono |
| 4. Desfecho | `emissao.documento.evento` atualiza `nfse_status` | Evento |
| 4a. CM | Só depois de `EMITIDO`; o `PREVISTO` não entra na fila nem no residual (P15). Rotina calcula o residual da INV (INV − Σ CM) e pede cancelamento, se zero, ou substituição, se maior que zero | REST assíncrono |
| 5. Conferência | `SOLICITADA` sem desfecho é consultada por `GET /emissao/documentos/{id}`, com os headers internos e o tenant | REST |

| Situação | Tratamento |
|---|---|
| Falha de rede ou 5xx | Continua `NAO_SOLICITADA`; nova chamada com a **mesma** chave, que devolve o mesmo documento |
| 409 do emissor (mesma chave, corpo diferente) | `ACAO_MANUAL`. Data e valores saem do documento gravado, para o corpo não variar |
| Outro 4xx no pedido | `ERRO`, sem `documento_fiscal_id`; usuário corrige e reenvia |
| Emissor em `ERRO` com documento já criado | `ACAO_MANUAL`, **sem reenvio**: a nota pode ter sido autorizada no provedor sem resposta, e o `GET` não prova o contrário. Conferir no provedor antes (N2) |
| Nota rejeitada | Fatura e lançamento continuam. Reenvio incrementa `tentativa` (chave nova), só depois de confirmar por `GET` que a anterior não foi autorizada. O emissor não tem endpoint de reenvio (A05) |
| Nota vigente da INV | A `AUTORIZADA` entre a INV e os CMs dela. É sobre ela que se cancela ou substitui |
| CM que zera a INV | `POST /emissao/documentos/{id}/cancelamento` da nota vigente; o CM não recebe `documento_fiscal_id` e fica `SOLICITADA`. Confirmado: nota vigente e CM passam a `CANCELADA`. Envia `revisao.motivo`, de 15 a 255 caracteres (N6) |
| Cancelamento recusado | **Não gera evento**: só o `GET` da nota vigente revela. `AUTORIZADO` com `mensagem` preenchida = recusado, CM vai para `ACAO_MANUAL`; com `mensagem` nula = ainda pendente (A05) |
| Nota da INV ainda sem desfecho, ou CM anterior em andamento | CM espera; CMs da mesma INV são tratados em ordem de `numero` |
| CM sobre INV `NAO_APLICAVEL` | O CM nasce `NAO_APLICAVEL` e não entra na fila (6.2.2) |
| CM que zera a INV, com INV `NAO_SOLICITADA`, `REJEITADA` ou `ERRO` | INV e CM vão para `NAO_APLICAVEL` |
| CM parcial, com INV `REJEITADA` ou `ERRO` | CM espera a INV ser reenviada e autorizada; depois substitui |
| INV ou CM anterior em `ACAO_MANUAL` | CM também vai para `ACAO_MANUAL`: a situação da nota é incerta (N2) |
| CM parcial (P05) | **Substituição**: nova NFS-e pelo residual, apontando a nota vigente. Exemplo (b): nota de 120 substituída por uma de 30. O CM guarda o `documento_fiscal_id` da substituta e fica `SOLICITADA`; autorizada, o CM vai para `AUTORIZADA` e a nota anterior para `SUBSTITUIDA` |
| Substituição rejeitada (município não permite, prazo vencido) | CM vai para `ACAO_MANUAL`, sem reenvio; a nota anterior continua valendo. Restituição ou compensação do ISS é feita no município |
| Vários códigos fiscais | Um documento, logo uma nota, por par `codigo_tributacao_nacional` + `nbs` (A03, N1, P09) |
| Retenções | **Não cobertas**: o client atual não envia as flags de retenção, então o cálculo não as devolve (N4) |
| IBS/CBS por fora | O total cobrado pode ser maior que o valor do serviço. O tributo não é lançado aqui (D17) |
| Antes do Sprint 5 | Nota emitida por fora. Os documentos nascem `NAO_APLICAVEL`, para a rotina não emitir em duplicidade quando for ligada |

| Status no emissor | `nfse_status` |
|---|---|
| `RASCUNHO`, `ASSINADO`, `TRANSMITIDO`, `CONTINGENCIA` | `SOLICITADA` |
| `AUTORIZADO` | `AUTORIZADA` |
| `REJEITADO`, `DENEGADO` | `REJEITADA` |
| `ERRO`, `INUTILIZADO` | `ACAO_MANUAL`, porque o documento já existe no emissor (N2). `ERRO` do módulo fica só para pedido recusado antes de criar documento |
| `CANCELADO` | `CANCELADA` |
| Nota substituída: status **não existe hoje**; criar no emissor | `SUBSTITUIDA` |

**Substituição no emissor (trabalho novo no `emissao-fiscal-service`)**

| Tema | Regra |
|---|---|
| Base | O XSD do projeto já prevê o grupo opcional `subst` na DPS (`chSubstda`, `cMotivo` 01 a 05 ou 99, `xMotivo`) e o evento `e105102`: `tiposComplexos_v1.00.xsd:343,382-408`. O emissor atual não implementa |
| Entrada | Campo opcional `substituicao` (NOVO) em `POST /emissao/documentos/nfse`: `documentoId` da nota a substituir, `codigoMotivo` e `motivo`. O emissor resolve a chave de acesso |
| Nomes | Neutros, sem contrato, fatura ou CM: o serviço é vendável separadamente |
| Motivo | Redução comercial usa 99, com `revisao.motivo` em `xMotivo`. **PENDENTE:** conferir no XSD o texto de cada código e o tamanho de `xMotivo` |
| Evento `e105102` | **PENDENTE:** confirmar na documentação do ADN se é gerado pelo sistema nacional ao receber a DPS com `subst` ou se o emissor precisa enviá-lo |
| Competência da substituta | **PENDENTE:** confirmar se repete a da nota original |
| NFS-e de crédito (`finNFSe=1`, NT 009) | **PENDENTE, fora do MVP.** Segundo fonte não confirmada (resposta de IA), vale só para IBS/CBS, com validações em evolução, e os motivos talvez não cubram redução comercial |

---

## 10. Decisões do Vitor

| ID | Pergunta | Estado | Decisão | Consequência |
|---|---|---|---|---|
| P01 | Tenants, SYAX ou ambos? | **DECIDIDO** | Tenants primeiro. SYAX, se quiser, é um tenant comum com lançamento pelo módulo | Sem Sprint 6 e sem mudança no billing |
| P02 | Quem valida a política contábil? | **PENDENTE, adiada** | O contador valida em momento posterior | O desenvolvimento segue. Ver tabela abaixo |
| P03 | Mês cheio ou pro rata? | **DECIDIDO** | Pro rata por dia no primeiro e no último mês | D07, 6.2 e 6.3 |
| P04 | Upgrade reinicia o prazo? | **DECIDIDO** | Mantém o fim original; `dataFim` na revisão permite mudar caso a caso | O preço informado é o do período restante |
| P05 | CM parcial na NFS-e? | **DECIDIDO** | Substituição da nota, como no padrão nacional; `ACAO_MANUAL` se o município ou o prazo não permitir | Trabalho novo no emissor, Sprint 5; pendências técnicas em 9.2 |
| P06 | Quais revisões exigem aprovação? | **DECIDIDO** | Cancelamento, crédito de serviço, crédito ou desconto informado toda revisão em que o cliente passe a pagar menos, com ou sem CM, e toda que encurte o contrato. No futuro, todas | Regra fixa e objetiva (6.2.5), sem motor de regras. Um nível só, sem faixa de valor |
| P07 | Renovação automática no MVP? | **DECIDIDO** | Sim, por contrato, sem reajuste de preço | Seção 7.1 |
| P08 | Em qual plano comercial? | **DECIDIDO** | Todos os planos, como argumento de venda | Sem trava por plano; o tenant ativa em `PUT /receita/config` |
| P09 | Serviços com códigos fiscais diferentes? | **DECIDIDO** | Uma fatura por par `codigo_tributacao_nacional` + `nbs` | O cliente final pode receber mais de uma fatura |
| P10 | Pedidos no relatório de receita? | **DECIDIDO** | Fora do MVP | Aviso na tela (A06) |
| P11 | O que fazer com as faturas do plano antigo enquanto a revisão espera aprovação? | **DECIDIDO** | Reter só as que a revisão pendente cancela ou altera (seção 7); `USO` continua liberado | Evita cobrar os dois planos; a fatura atrasa até a decisão. Melhoria pós-MVP na seção 13: faturar o valor antigo e ajustar depois |
| P12 | A pendência tem prazo? | **DECIDIDO** | `CANCELAMENTO` não expira; os demais tipos expiram em 15 dias e viram `REJEITADA` | Cancelamento esquecido segura faturas recorrentes, renovação e outras revisões, menos `USO`, sem limite; depende do alerta (seção 7) |
| P13 | Uma linha pode terminar depois do contrato? | **DECIDIDO** | Não, salvo se a mesma revisão estender o contrato | `novaDataFimContrato`; as linhas permanentes são prolongadas junto, com cobrança nas datas próprias de cada parcela (6.2.4) |
| P14 | E se o crédito passar do saldo diferido? | **DECIDIDO** | Aceitar até o valor faturado; o excedente vira estorno de receita (catch-up) na competência F | Uma revisão só, com crédito bruto, INV separada do plano novo e total final em destaque. O crédito fica como saldo do cliente, a abater ou reembolsar fora do módulo |
| P15 | Em revisão com data futura, quando sai o CM? | **DECIDIDO** | Cronograma recalculado na aprovação; CM `PREVISTO`, emitido na data efetiva, com a NFS-e | Mesmo job das faturas; a receita até a data efetiva fica intacta. Fatura não emitida: no `MENSAL` é reduzida sozinha; no `A_VISTA` fica cheia, salvo desconto informado e aprovado (6.2.2) |
| P16 | Dá para cancelar com data anterior à de um upgrade já agendado? | **DECIDIDO** | Não no MVP: o cancelamento vale a partir da data do upgrade | Sem desfazer revisão aplicada; em troca, o cliente fica até a data do upgrade ou recebe crédito |

**P02: o que fica caro mudar depois da primeira competência fechada.** `lancamento` é append-only e não há reabertura, então mudar uma regra exige AJUSTE na competência aberta e explicação na DRE.

| Item a validar | Custo depois de fechar | Por quê |
|---|---|---|
| Prospectivo × catch-up por tipo de revisão (6.1) | **Alto** | Muda o valor de meses já fechados, contrato a contrato |
| Reconhecer tudo no cancelamento sem reembolso | **Alto** | Receita antecipada já teria entrado na DRE |
| Receita bruta × líquida e diferimento de ISS/PIS/COFINS (D17) | **Alto** | O histórico não guarda o tributo separado |
| Peso do pro rata: mês cheio = 1, e não dias corridos do ano (D07) | Médio | Diferenças pequenas, em todos os contratos |
| Rateio de pacote por preço individual | Médio | Só contratos com mais de uma obrigação |
| Estorno em Receita × conta de deduções | Médio | Lançamentos antigos ficam na conta antiga; o CSV pode reclassificar |
| CPC 47 × norma para PMEs | Médio | Depende de quais regras acima mudarem |
| Estorno de receita quando o crédito passa do diferido (P14) | **Alto** | Muda a receita do mês e a conta usada |
| Data do CM em revisão com data futura (P15) | Médio | Muda o mês do faturado e da nota, não o do reconhecido |
| Códigos de conta e apresentação do ativo de contrato (D16) | Baixo | Só exportação e relatório |

Recomendação: obter a validação dos itens de custo alto antes de o **primeiro tenant real** fechar uma competência.

---

## 11. Fatos do código (itens V)

Evidência completa em arquivo:linha no parecer v1.

| ID | Veredito | Fato confirmado | Onde afeta |
|---|---|---|---|
| V01 | EXISTE | `operacoes-service` na porta 8089, com vendas, compras e estoque | Seção 2 |
| V02 | EXISTE DIFERENTE | `tenant_id` é `BIGINT`/`Long`; `BaseTenantEntity`; `findById` sem filtro; filtro desligado em job | DDL, payload, jobs |
| V03 | EXISTE | PK `UUID`; enum como string. `JSONB` exige mapeamento JSON na entidade | DDL |
| V04 | EXISTE DIFERENTE | `created_at`, `updated_at`, `created_by`, `last_updated_by`. `created_by` e `last_updated_by` são `uuid` | DDL |
| V05 | EXISTE DIFERENTE | Só cobra tenants do SYAX; eventos sem período nem estorno; envio não garantido | 9.1, P01 |
| V06 | EXISTE | `cadastros.cliente`, ID `uuid`, sem FK física; validação por API interna | Seção 5 |
| V07 | EXISTE | Estabelecimento existe; nulo = estabelecimento próprio | `estabelecimento_id` opcional |
| V08 | EXISTE DIFERENTE | Serviço é `cadastros.produto` com tipo `SERVICO` e códigos fiscais | `produto_id` |
| V09 | EXISTE | Pasta por schema, `<schema>-schema-NNN.yaml`, include manual; sem precedente de trigger | Seção 3 |
| V10 | EXISTE | `EXPORT_SCHEMAS` é lista fixa; tabelas são descobertas. Expurgo não encontrado | Sprint 1 |
| V11 | EXISTE DIFERENTE | JSON `snake_case` no operacoes; DLT não existe nele | Seção 4 |
| V12 | EXISTE DIFERENTE | Outbox em tabela só no emissor, não compartilhado | D12 |
| V13 | NÃO EXISTE | `approval_*` só em spec; padrão real é status + permissão | D18, P06 |
| V14 | NÃO EXISTE | Sem plano de contas, contabilidade ou DRE real | CSV; seção 13 |
| V15 | EXISTE DIFERENTE | `emissao-fiscal-service` emite NFS-e por REST, responde 202, não consome evento, publica `emissao.documento.evento` | 9.2 |
| V16 | NÃO EXISTE | Sem contas a receber ou a pagar | Baixa manual |
| V17 | EXISTE | `AuditEventDTO`, tópico `audit.events`; ator obrigatório; DTO sem `tenantId` | Seções 4 e 7 |
| V18 | EXISTE DIFERENTE | Rotas por lista de `Path=`; `/api/v1/...`; tudo não público exige JWT | Seção 5 |
| V19 | EXISTE DIFERENTE | `DOMINIO_ACAO`, nunca `_LER`; seed precisa conceder ao `PROPRIETARIO` | Seção 5 |
| V20 | EXISTE DIFERENTE | Lock distribuído é do billing; operacoes sem Redis | Dispensado |
| V21 | EXISTE | `jb-*`/PrimeNG | Seção 8 |
| V22 | EXISTE DIFERENTE | Fiscal cobre serviço, mas o emissor nunca o chama: o operacoes calcula antes | 9.2 |
| V23 | NÃO EXISTE | Sem colisão de schema, tabela ou rota. Evitar classes parecidas com `DocumentoFiscal`; "Receita" na tela já significa Receita Federal | Nomes |
| V24 | EXISTE | `GlobalExceptionHandler`, `Constants`; cobertura mínima do operacoes é 70% | Seções 3 e 14 |
| V25 | EXISTE DIFERENTE | Idempotência HTTP só no emissor; 409 se o corpo mudar | Seções 5 e 6.2 |

---

## 12. Riscos

| Risco | Impacto | Mitigação |
|---|---|---|
| Regra contábil errada descoberta após fechamentos; P02 foi adiada e o módulo será vendido em todos os planos (P08) | Alto | Validar os itens de custo alto da seção 10 antes do primeiro fechamento real; correção por AJUSTE |
| Mesmo serviço faturado por pedido e por contrato (A06) | Alto: nota e cobrança em duplicidade | P10: aviso na tela e orientação; sem trava automática no MVP |
| Rotas do gateway em produção (A07, confirmado por leitura, não executado): `application-prod.properties` substitui a lista de rotas; sobram só auth e cadastro, apontando para `localhost`. Problema **pré-existente**, atinge todas as rotas | Alto: módulo inacessível | Corrigir `application-prod.properties` antes do primeiro deploy |
| Substituição recusada pelo município ou fora do prazo (P05) | Médio | `ACAO_MANUAL` visível na tela; ISS a maior tratado no município |
| Substituição depende de pontos não confirmados do ADN (9.2) | Médio | Resolver os PENDENTES antes de iniciar o Sprint 5; até lá, CM parcial fica em `ACAO_MANUAL` |
| Renovação automática cobrar valor inesperado (P07) | Médio | Preço previsto no aviso de 30 dias; opção desligada por padrão |
| Cancelamento de nota recusado em silêncio (A05) | Médio | Conferência por `GET` |
| Heap de 320 MB compartilhado | Médio | SQL set-based, CSV em streaming, paginação |
| Tenant entrar com contratos em andamento | Alto: receita antiga cairia toda no primeiro mês | Implantação: cadastrar só o **saldo a reconhecer** e os meses restantes, com INV `origem = IMPLANTACAO` (`NAO_APLICAVEL` para NFS-e e fora da exportação contábil) |
| Revisão retroativa em mês fechado | Baixo | Passo 7: AJUSTE na primeira competência aberta |
| Cancelar com serviço prestado e não faturado | Médio: a fórmula estorna a receita | A simulação alerta com o valor; o usuário lança uma revisão `USO` a qualquer momento, inclusive com o cancelamento pendente (seção 5). O estorno e o `USO` se compensam |
| Cancelamento pendente esquecido (P12) | Alto: faturas e renovação retidas sem limite e, se reprovado, várias cobranças e notas no mesmo dia | Alerta fixo na tela; quantidade e valor retidos na confirmação |
| Nota só cancelada ou substituída na data efetiva (P15) | Médio: esperar pode estourar o prazo do município para cancelar ou substituir | Se recusada, `ACAO_MANUAL`, como na P05. A simulação avisa quando a data é futura |
| Saldo credor do cliente esquecido (P14) | Médio: não há contas a pagar no sistema | Valor na resposta da API e no detalhe do contrato |
| Operador esquecer o desconto na fatura `A_VISTA` não emitida | Médio: o cliente é cobrado pelo período inteiro, ou pelos dois planos | A simulação alerta e sugere o valor não usado; o aprovador vê o mesmo alerta. Upgrade mais caro sem desconto não passa por aprovador |
| Troca com saldo positivo esconder a redução de um item (P06) | Baixo: passa sem aprovação | A composição aparece na simulação; exigir em todas é a evolução prevista |

---

## 13. Fora do MVP

| Item | Quando incluir |
|---|---|
| Reconhecimento por marco, percentual de conclusão ou ponto no tempo | Primeiro cliente de projeto ou implantação |
| Modificação não distinta (21(b)), componente de financiamento, estimativa de contraprestação variável | Exigência do contador ou auditoria |
| Custo para obter contrato (comissões) | Pedido de cliente |
| Perda esperada de crédito e suspensão por inadimplência | Com o contas a receber |
| Diferimento dos tributos sobre receita | Decisão do contador (P02) |
| Reajuste de preço e e-mail de aviso na renovação | Pedido de cliente |
| Receita de pedidos do O2C (P10) | Quando o relatório precisar cobrir toda a receita |
| Aprovação para todas as revisões (P06) | Decisão futura: ampliar a lista de tipos |
| Aprovação por alçada (faixa de valor, múltiplos níveis, aprovador ≠ solicitante) | O `PENDENTE_APROVACAO` é o ponto de encaixe; modelo de referência: `approval_regra`/`approval_request` em `spec/financeiro/Fin.md` §F7 |
| Integração do módulo com o billing (P01) | Se o lançamento manual do SYAX não bastar; exige período e estorno nos eventos |
| Publicação de `receita.documento.emitido` | Quando o AR existir |
| Integração com `contabil.lancamento` do futuro `financeiro-service` | Quando ele existir (V14) |
| Reabertura de competência, multimoeda | Quando houver demanda real |
| Desfazer revisão aplicada, inclusive cancelar antes da data de um upgrade agendado (P16), alinhar vencimentos de add-on, avisar pendência por e-mail | Pedido de cliente |
| Enquanto o aditivo está pendente, **faturar o valor antigo** e fazer o ajuste retroativo depois da decisão, em vez de reter a fatura (P11) | Logo após o MVP. O ajuste usaria o CM e o AJUSTE que já existem |
| Consolidar ou escalonar as faturas retidas quando o cancelamento é reprovado (P12) | Quando acontecer com um cliente real; no MVP a confirmação mostra quantidade e valor |
| Abater o saldo credor na próxima fatura e reembolso (P14) | Com o contas a receber e a pagar |
| NFS-e de crédito para IBS/CBS (P05) | Quando a regra estiver confirmada e estável |

---

## 14. Sprints

Sem estimativa de prazo. A ordem é por dependência.

**Roteiro de teste antes do código.** Em todo sprint, o roteiro de teste é escrito **antes** da implementação, por um **agente independente** (não o que vai codar), a partir desta spec, sem receber o desenho nem a lista de arquivos do implementador. Não precisa rodar em paralelo.

| Escopo do Sprint 1 | Detalhe |
|---|---|
| Endpoints | `PUT /receita/config`, `GET /receita/contratos` e `/{id}`, `POST` e `PUT /receita/contratos`, `POST /receita/contratos/{id}/ativar`, `GET /receita/contratos/{id}/cronograma` |
| Cadastro | `ReferenciasDTO.ProdutoRef` passa a devolver `codigoTributacaoNacional` e `nbs` (hoje só `codigoServico`); o client do operacoes acompanha, e os testes dos dois lados são revisados |
| Permissões | `auth-schema-026` semeia de uma vez todas as permissões `RECEITA_*` da seção 5, para não criar um changelog por sprint |
| Documentos | A ativação grava as INV **todas `PREVISTO`**, mesmo vencidas, sem número nem lançamento. O job do Sprint 2 emite as vencidas. Os passos 5 e 9 da 6.2 (`EMITIDO` e lançamentos) passam a valer no Sprint 2 |

| Sprint | Entrega | Pronto quando |
|---|---|---|
| 0 | Decisões tomadas (seção 10); P02 segue pendente, sem travar | Nenhum bloqueador aberto |
| 1. Núcleo | Changelog `receita-schema-001`; rascunho e ativação; `ratear` com pesos por dia; contrato, obrigação e ativação (revisão 0); `auth-schema-026` com concessão; rota no gateway e CORS; `"receita"` em `EXPORT_SCHEMAS`; Testcontainers/Failsafe no módulo (A04) | Exemplo (a) gera 12 linhas de 10,00; 100/12 fecha em 100,00; 15/01 a 14/01 gera 5,48 · 11 × 10,00 · 4,52; tenant A não lê dados do B; proprietário existente acessa |
| 2. Fatura e fechamento | `@EnableScheduling`; emissão diária, lançamentos, fechamento mensal, auditoria com `SYSTEM_ACTOR_ID` | Exemplo (a) completo; job executado duas vezes, ou em paralelo, gera os mesmos lançamentos |
| 3. Revisões | Algoritmo da seção 6, simulação, CM, solicitar, aprovar, reprovar, desistir e expirar, consulta de pendências, retenção da emissão, CM agendado, excedente da P14, extensão do contrato (6.2.4), redução de fatura `MENSAL` e desconto em fatura não emitida, regra de aprovação (6.2.5), `USO` com pendência, renovação e encerramento (7.1) | Exemplos (b), (c) e todas as variantes; revisão no meio do mês e retroativa; todos os tipos do requisito 3; invariante do passo 8 em todos; renovação executada duas vezes cria um só período; aprovar duas vezes aplica uma só; exemplos da 6.2 e da 6.2.2 conferem |
| 4. Relatórios e tela | Relatório, CSV, telas do tenant, aba de pendências e alerta de cancelamento parado, aviso de renovação, implantação de contratos em andamento | Relatório bate com a soma dos lançamentos nos três exemplos; escopo "só contratos" visível |
| 5. NFS-e | **No emissor:** substituição de nota (9.2), após resolver os PENDENTES. **No operacoes:** método novo no client do fiscal-service (ISS, sem retenções), chamadas ao cadastro (emitente, destinatário, produto), pedido ao emissor, consumer com DLT (A02), conferência por `GET`, cancelamento e substituição por CM | Reenvio com a mesma chave não duplica nota; rejeição pode ser corrigida; recusa de cancelamento ou de substituição aparece como pendência; exemplo (b) termina com notas de 30 e 240 |

| Antes do primeiro deploy em produção | Corrigir A07 (rotas do gateway em `application-prod.properties`) |
|---|---|

| Teste obrigatório | Tipo |
|---|---|
| `ratear`: soma exata, valor negativo, 1 mês, pesos diferentes, meses parciais, fevereiro de 28 e 29 dias | Unitário |
| Três exemplos e variantes como oráculo numérico | Unitário |
| Concorrência entre revisão e fechamento; UPDATE em `lancamento` rejeitado; índices parciais e `JSONB` | Integração com PostgreSQL (Testcontainers; o H2 atual não suporta) |
| Renovação: preço após upgrade com fim mantido, cancelamento pendente, execução atrasada | Unitário |
| Aprovação: aprovar pendente aplica de fato e não cai no replay (R1); duas aprovações simultâneas; segunda pendente recusada pelo índice; aprovação após fechar o mês | Integração com PostgreSQL |
| Cancelamento com M < A e duas obrigações: um AJUSTE por obrigação, valores da 6.2 (R2) | Unitário e integração (índice único) |
| Emissão com pendente: retém a partir de D, emite as anteriores, libera ao reprovar, desistir ou expirar (R3, R6) | Integração |
| Cada linha da 6.2.1, ao solicitar e ao aprovar (R4, R10, R11) | Unitário |
| Parcelas `MENSAL`: 9 a partir de 01/04 ou de 16/04, 12 de 15/01 a 14/01, início no dia 31 (R8) | Unitário |
| Linha com fim posterior recusada; aceita com `novaDataFimContrato`, com o plano principal prolongado (30,00), renovado (120,00) e encerrado junto com a continuação (R9, P13) | Unitário |
| Transições de status do contrato; CM sobre INV `NAO_APLICAVEL` (R13, R14) | Unitário |
| Crédito de 100 com diferido de 90: excedente −10 em abril; data futura e retroativa (−15,00 em junho); crédito acima da INV recusado, contando CM `PREVISTO` (P14) | Unitário |
| CM com data futura: `PREVISTO` na aprovação, sem número, lançamento nem NFS-e; emitido na data; não retido por outra pendente; mantido por revisão posterior; meses anteriores intactos (P15) | Integração |
| Cancelamento não expira e os demais expiram em 15 dias; reprovado depois de meses, renova e emite tudo (P12) | Integração |
| `USO` com cancelamento pendente: aceita e faturada na hora; a aprovação posterior dá o mesmo resultado que daria sem ela; em contrato `CANCELADO`, recusada a partir da data efetiva | Integração |
| Fatura não emitida que cobre D: 10,00 → 5,00 e total 275,00 no upgrade, 35,00 no cancelamento; retida enquanto pendente, com o mesmo valor aprovando antes ou depois do vencimento | Unitário e integração |
| `A_VISTA` não emitida: segue em 240,00 sem desconto; 140,00 com 100,00; 66,67 com 173,33; mesmo total e receita se a INV for emitida antes de aplicar; desconto acima do item recusado; renovação sem o desconto | Unitário e integração |
| Aprovação (6.2.5): +155,00 não exige; −40,00 e −42,50 exigem; variação zero não exige; crédito informado e contrato encurtado exigem mesmo com variação positiva | Unitário |
| Contrato: rascunho grava e edita sem criar `obrigacao`; ativar duas vezes gera uma só revisão 0; `numero` repetido dá 409 (N1) | Integração |
| Linha futura como destino do rateio não recebe receita antes de `data_inicio`; continuação com cronograma próprio; upgrade com extensão e CM de 90 dá excedente zero (N2, N5) | Unitário |
| Retenção: só as faturas atingidas; `A_VISTA` antes de D sai sem desconto e fica retida com desconto; aprovação tardia dá o mesmo total (N4) | Integração |
| Renovação de 240 de 16/04 a 31/12 = 338,82, também em `preco_individual`; renovação aceita com fim posterior ao do contrato (N6) | Unitário |
| INV cancelada mantém itens e total; redução registra o valor anterior na auditoria; revisão sem aprovação grava `aplicada_em`; `USO` futura recusada (N7 a N9) | Integração |
| Continuação `MENSAL` de 30,00: três faturas de 10,00 nas datas próprias, nenhuma na aprovação (P13) | Unitário |
| Total final na simulação: 120 − 100 + 20 = 40 (P14) | Unitário |
| Acesso entre tenants em todos os endpoints | Integração |
| Cobertura mínima do módulo | 70% (V24) |

---

## 15. Rastreio dos requisitos

| Requisito | Onde |
|---|---|
| 1. Contrato → obrigações → cronograma | Seções 3, 6.3, 6.5 |
| 2. INV, CM e vínculo com obrigação | Seção 3 (`documento`, `documento_item`), 6.6 |
| 3. Revisões sem reescrever o passado | Seções 6 e 7.1, D06 |
| 4. Job idempotente por tenant | Seção 7, D09 |
| 5. Relatórios | Seção 8 |
| 6. NFS-e na fatura, receita na competência | Seções 7, 8 e 9.2 |

---

## 16. O que mudou na v2

> Registro histórico. Linhas marcadas **Superado** não valem mais; em qualquer divergência, valem as seções 1 a 15.

| ID do parecer | Ajuste aplicado |
|---|---|
| B1 / V02 | `tenant_id BIGINT` em todas as tabelas; `tenant_id` numérico no payload; `BaseTenantEntity`, `findByIdAndTenantId` e tenant explícito nos jobs |
| V01 | Seção 2 fixada em "existe"; risco de o serviço não existir retirado |
| V03 | Nota sobre mapeamento de `JSONB` na seção 11 |
| V04 | Colunas renomeadas; `updated_at`/`last_updated_by` nas tabelas mutáveis; `created_at` em todas. Tipo de `created_by` PENDENTE (**superado na v3:** é `uuid`) |
| V05 | **Superado na v4 (P01): sem mudança no billing e sem Sprint 6.** Texto da v2: mudança no billing obrigatória; uso pelo SYAX no Sprint 6 condicional |
| V06 | Validação de referências no cadastro ao criar contrato e revisão |
| V07 | Nenhum ajuste: coluna já era opcional |
| V08 | `servico_id` → `produto_id` |
| V09 | Nome do changelog, `dbms`, `rollback` e include no master |
| V10 | `EXPORT_SCHEMAS` no Sprint 1 |
| V11 | Payload em `snake_case`, tópico em `Constants`. `send(...).get()` não aplicado: o módulo não publica evento de negócio no MVP |
| V12 / D12 | **Consequência de V15:** `publicado_em` removido; `nfse_status` é a fila. O parecer permitia manter, mas a coluna ficaria sem uso |
| V13 / D18 | `approval_request_id` removido; `RECEITA_REVISAO_APROVAR` e rotas aprovar/reprovar; P06 sem limite por valor |
| V14 | Integração futura com `contabil.lancamento` na seção 13 |
| V15 / D15 | REST após commit, `documento_fiscal_id`, consumo de `emissao.documento.evento`. `receita.documento.emitido` fica só como contrato, sem publicação no MVP, por não ter consumidor |
| V16 | Justificativa de "AR local" retirada da seção 2; baixa manual mantida |
| V17 | `audit.events`, ações em `Constants`, `SYSTEM_ACTOR_ID` |
| V18 | Prefixo `/api/v1/receita/**` e predicado no gateway |
| V19 | `_LER` → `_VISUALIZAR`; `auth-schema-026` com concessão ao `PROPRIETARIO` |
| V20 | Lock distribuído dispensado |
| V21 | Padrão de tela citado na seção 8 |
| V22 | 9.2: o operacoes calcula o ISS pelo fiscal-service antes de pedir a nota |
| V23 | Cuidado com nomes registrado na seção 11 |
| V24 | 409 em vez de violação de UNIQUE; cobertura de 70% |
| V25 | 409 quando a mesma chave vem com outro corpo |
| D01 | Organização em camada/domínio |
| D06 / A04 | Trigger mantido; Testcontainers no Sprint 1 |
| D14 | Heap real de 320 MB |
| A01 | `@EnableScheduling` no Sprint 2; `SYSTEM_ACTOR_ID` nas chamadas internas |
| A02 | Consumer com DLT no Sprint 5 |
| A03 | Um documento por código de serviço; coluna `codigo_servico` em `obrigacao`; P09. **Superado na v3 (N1):** par `codigo_tributacao_nacional` + `nbs` |
| A05 | Chave `documentoId` + `tentativa`; cancelamento por REST com conferência; `ERRO` e `CANCELADA` em `nfse_status`; tabela de situações em 9.2. `nfse_referencia` removida: `documento_fiscal_id` a substitui |
| A06 | Escopo "só contratos" nas seções 2, 8, 12 e 13; P10 |
| A07 | Risco e checagem antes do deploy; continua PENDENTE (**superado na v3:** confirmado por leitura) |
| A08 | `Idempotency-Key` no CORS, Sprint 1 |
| A09 | Não aplicado: é do repositório, não do plano |
| D02 a D05, D07 a D11, D13, D16, D17, D19 | Sem ajuste pedido |

---

## 17. O que mudou na v3

> Registro histórico, com a mesma regra da seção 16.

| ID do parecer v2 | Ajuste aplicado |
|---|---|
| N1 | `obrigacao.codigo_servico` trocado por `codigo_tributacao_nacional` + `nbs`; agrupamento pelo par nas seções 3, 6.2 (passo 5), 9.2 e P09 |
| N2 | Reenvio só em `REJEITADA` ou em `ERRO` sem `documento_fiscal_id`; `ERRO` com documento no emissor vira `ACAO_MANUAL` (seções 5 e 9.2) |
| N3 | Seção 5: estabelecimento validado por endpoint próprio, separado de cliente e produtos |
| N4 | 9.2 e Sprint 5: método novo no client fiscal, chamadas ao cadastro listadas, retenções marcadas como não cobertas |
| N5 | Seção 7, índice `ix_documento_fila_nfse` e linhas de CM em 9.2: emissão só de INV; CM acompanhado por `documento_original_id` |
| N6 | `motivo` de 15 a 255 caracteres quando o CM cancela nota. **Superado na v4 (P05):** vale para toda revisão com CM |
| V04 | `created_by` e `last_updated_by` confirmados como `uuid`; PENDENTE retirado das seções 3 e 11 e do Sprint 0 |
| A07 | Confirmado por leitura; risco e checagem de deploy passam a pedir a correção de `application-prod.properties` |
| Rota do `GET` e status do emissor | `GET /emissao/documentos/{id}` e mapa de status em 9.2. **Diferença do parecer:** `ERRO` e `INUTILIZADO` vão para `ACAO_MANUAL`, e não `ERRO`, para cumprir N2 |
| P05 | **Superado na v4:** o CM parcial **substitui** a nota; `ACAO_MANUAL` só se a substituição for recusada. Texto da v3: o exemplo (b) cai em `ACAO_MANUAL` |

---

## 18. O que mudou na v4

> Registro histórico, com a mesma regra da seção 16.

| Decisão | Ajuste aplicado |
|---|---|
| P01 | Sprint 6, evento do billing, mudança no billing e coluna `id_externo` removidos; D02 e 9.1 simplificados |
| P02 | Continua pendente e deixa de travar o Sprint 3; tabela do que fica caro mudar na seção 10 |
| P03 | Pesos por dia (D07, 6.3); `data_efetiva` na revisão e `data_inicio`/`data_fim` na obrigação, no lugar de competência e quantidade de meses; 6.2 reparte o mês da revisão; novos casos e testes. (a) e (c) não mudaram |
| P04 | `dataFim` opcional; exemplo (b) refeito com fim em 31/12/2027; 12 meses vira variante |
| P05 | CM parcial substitui a nota: `SUBSTITUIDA`, regras em 9.2, trabalho no emissor no Sprint 5. Substitui o que N5 e N6 previam só para CM total; `motivo` passa a valer para todo CM |
| P06 | **Superado em 26/12/2026 e ampliado na v8:** vale a regra da 6.2.5 (D18). Texto da v4: só os dois primeiros |
| P07 | D20, seção 7.1, `renovacao_meses`, `obrigacao.preco`, tipo `RENOVACAO`, rota e permissão de edição |
| P08 | Sem restrição por plano |
| P09 | Sem mudança |
| P10 | Fora do MVP, sem mudança |

---

## 19. O que mudou na v5

Achados do VALIDATOR sobre a v4. **Ajustes não revalidados.** Registro histórico, com a mesma regra da seção 16.

| Achado | Gravidade | Ajuste aplicado |
|---|---|---|
| R1 | Bloqueador | `solicitar` e `aplicar` separados; a aprovação relê a revisão com a trava e não olha a chave (D21, 6.2) |
| R2 | Bloqueador | Um AJUSTE por obrigação e revisão, somando correção e resíduo; resíduo do cancelamento rateado por `valor_alocado` (6.2, passo 7) |
| R3 | Bloqueador | Emissão retida a partir de D enquanto pendente (seção 7, P11) |
| R4 | Alta | Uma pendente por contrato (`ux_revisao_pendente`), que bloqueia as demais revisões; revalidação ao aprovar; 409 se a obrigação já foi encerrada (D22, 6.2.1) |
| R5 | Alta | `GET /receita/revisoes` e `/{id}` com simulação; permissão `RECEITA_REVISAO_VISUALIZAR`; aba de pendências (seções 5 e 8) |
| R6 | Alta | **Superado em parte na v6 (P12):** cancelamento não expira. Texto da v5: expira em 15 dias, rota de desistência e destaque na tela (seções 5, 7 e 8, P12) |
| R7 | Alta | `naturezaCredito` e `creditos[].obrigacaoId` (seção 5) |
| R8 | Alta | INV por vencimento e par fiscal; parcelas mensais definidas (6.2.2) |
| R9 | Alta | **Ampliado na v6 (P13):** pode passar se o contrato for estendido junto. Texto da v5: add-on não passa do fim do contrato; `contrato.data_fim` recalculada a cada revisão (6.2.1, 6.2.3, 7.1, P13) |
| R10 | Média | Tabela de validações, aplicada ao solicitar e ao aprovar (6.2.1) |
| R11 | Média | **Superado na v6 (P14):** é aceito e o excedente vira catch-up. Texto da v5: crédito acima do saldo diferido é recusado com 409 (6.2, passo 6, P14) |
| R12 | Média | **Superado em parte na v6 (P15):** com data futura, nasce `PREVISTO`. Texto da v5: CM emitido no dia da aplicação; competência = `max(mês da emissão, A)` (6.2.2, P15) |
| R13 | Média | CM sobre INV `NAO_APLICAVEL` nasce `NAO_APLICAVEL` (6.2.2, 9.2) |
| R14 | Média | Transições para `CANCELADO` e `ENCERRADO` (6.2.3, 7.1) |
| R15 | Média | Revisão `USO` é a fatura avulsa, sem rota nova (seções 5 e 12) |
| R16 | Baixa | `decidido_por`, `decidido_em` e `motivo_decisao` em `revisao` (seção 3) |
| R17 | Baixa | Trechos contraditórios das seções 16 a 18 marcados como superados |

---

## 20. O que mudou na v6

Decisões do dono do produto sobre P11 a P15. **Ajustes não revalidados pelo VALIDATOR.** Registro histórico, com a mesma regra da seção 16.

| Decisão | Ajuste aplicado |
|---|---|
| P11 | Retenção mantida; faturar o valor antigo e ajustar depois entrou na seção 13 |
| P12 | `CANCELAMENTO` fora da expiração; alerta de cancelamento parado; efeito na retenção e na renovação descrito (seções 7, 7.1, 8 e 12) |
| P13 | `novaDataFimContrato`, coluna `continua_de_id` e linhas de continuação (seções 3 e 5, 6.2.1 e 6.2.4) |
| P14 | 409 retirado; passo 6 calcula o excedente e o passo 7 o lança como AJUSTE em F; saldo credor do cliente em toda revisão com CM (6.2, seção 4). O teto do crédito passa a ser só o valor faturado |
| P15 | CM com `data_prevista = max(D, hoje)`, emitido pelo job das faturas; CM não é retido e conta no resíduo e no saldo creditável (6.2.2, seções 7 e 9.2) |
| Simplificação | AJUSTE nunca é substituído. Troca a exceção da v5, que valia só para `FALHA_PASSADA` |

---

## 21. O que mudou na v7

Complementos do dono do produto às decisões da v6. **Ajustes não revalidados pelo VALIDATOR.** Registro histórico, com a mesma regra da seção 16.

| Tema | Ajuste aplicado |
|---|---|
| P14 | Crédito bruto e INV separada mantidos; total final do contrato em destaque na simulação e na aprovação (6.2.1, seções 5 e 8) |
| P13 | Extensão do plano principal mantida; datas de faturamento próprias explicitadas (6.2.4) |
| P12 | `USO` liberada com revisão pendente, por regra de tipo e sem flag (D22, 6.2.1, seção 7). Consolidar ou escalonar faturas retidas: seção 13 |
| P15 | **Superado em parte na v8:** a redução automática vale só para `MENSAL`. Texto da v7: fatura não emitida que cobre a data efetiva é reduzida à parte usada, também em `A_VISTA` (6.2, passo 5, e 6.2.2) |
| P11 | Consequência do item anterior: a retenção passa a olhar o fim do período cobrado, coluna `documento_item.coberto_ate` (seções 3 e 7) |

---

## 22. O que mudou na v8

Decisões do dono do produto sobre a v7. Registro histórico, com a mesma regra da seção 16.

| Tema | Ajuste aplicado |
|---|---|
| P06 | Exige aprovação toda revisão em que o cliente passe a pagar menos, com ou sem CM; regra objetiva por variação do total, na nova 6.2.5 (D18, `solicitar`, `exigeAprovacao` na simulação) |
| `A_VISTA` não emitida | Mantém o valor cheio; a redução automática fica só no `MENSAL` (6.2, passo 5, e 6.2.2) |
| Desconto em fatura não emitida | `creditos[]` aceita INV `PREVISTO` e abate o próprio item, sem CM, com motivo e aprovação (seção 5, 6.2.1 e 6.2.2) |

---

## 23. O que mudou na v9

Achados do VALIDATOR sobre a v8 e decisões do dono do produto. **Ajustes não revalidados: conferir ao implementar.**

| Achado | Ajuste aplicado |
|---|---|
| N1 | `contrato.obrigacoes_rascunho`, corpo do `POST`, `PUT` do rascunho e chave `INICIAL:{contratoId}` (seções 3 e 5, 6.2) |
| N2 | Pesos e linhas a partir de `max(D, data_inicio)`; cronograma da continuação gravado no passo 5 (6.2) |
| N3 | Encurtar o contrato sempre exige aprovação (6.2.5) |
| N4 | Retenção só das faturas que a pendente cancela ou altera, marcadas em `documento.retido_por_id` (seções 3 e 7). Substitui a consulta por data da v7 |
| N5 | Excedente sem as continuações; `dataFim` nulo usa o fim novo (6.2, passo 6, e seção 5) |
| N6 | `RENOVACAO` fora do teto de fim; preço por dia; `preco_individual` e `valor_alocado` definidos (6.2.1 e 7.1) |
| N7 | INV `CANCELADO` mantém itens e total; valor anterior da reduzida na auditoria (seção 3, 6.2 e 6.2.2) |
| N8 | Revisão sem aprovação nasce com `aplicada_em` (6.2) |
| N9 | `USO` só até hoje; `coberto_ate` definido por tipo (6.2.1 e 6.2.2) |
| P16 | Cancelamento anterior a upgrade agendado fica para depois do MVP |
| PENDENTE fechado | `SYSTEM_ACTOR_ID` é UUID válido (seção 3) |

---

## Tabela de validação final

| Item | Veredito | Evidência | Ajuste aplicado na v2 | Pendência (rodada 2) |
|---|---|---|---|---|
| V01 | EXISTE | `pom.xml` (módulo `operacoes-service`); `gateway/src/main/resources/application.yml:25-28`; `OPS/domain/vendas/Pedido.java:32`; `LB/db.changelog-master.yaml:306-367` | Seção 2 fixada em "existe"; risco de o serviço não existir retirado | — |
| V02 | EXISTE DIFERENTE | `OPS/repository/filter/BaseTenantEntity.java:12,16-17` (`Long`); `LB/vendas/vendas-schema-001.yaml:30-31` (`bigint`); `OPS/util/SecurityUtils.java:24-26`; `OPS/infra/config/TenantInterceptor.java:21`; `OPS/repository/filter/TenantFilterAspect.java:21-28` | `tenant_id BIGINT` em todas as tabelas; `tenant_id` numérico no payload; `BaseTenantEntity`, `findByIdAndTenantId` e tenant explícito nos jobs | — |
| V03 | EXISTE | `OPS/domain/vendas/Pedido.java:37-40` (UUID), `:46-49` (`EnumType.STRING`) | Nota sobre mapeamento de `JSONB` na seção 11 | — |
| V04 | EXISTE DIFERENTE | `LB/vendas/vendas-schema-001.yaml:125-138` (`created_at`, `updated_at`, `created_by`, `last_updated_by`); `Pedido.java:162-174`; `CONST:1216` | Colunas renomeadas; `updated_at`/`last_updated_by` nas tabelas mutáveis; `created_at` em todas. Tipo de `created_by` PENDENTE | created_by é uuid (retirado o PENDENTE na v3) |
| V05 | EXISTE DIFERENTE | `billing-service/.../infra/kafka/KafkaBillingProducerService.java:19-22,25-70`; `.../services/webhook/handler/PaymentReceivedHandler.java:99-123` | 9.1: mudança no billing passa a ser obrigatória; uso pelo SYAX sai do Sprint 5 para o Sprint 6 condicional; P01 atualizado | — |
| V06 | EXISTE | `cadastro-service/.../domain/Cliente.java:29` (`cadastros.cliente`); `LB/vendas/vendas-schema-001.yaml` (`cliente_id` uuid, "sem FK física, valida via API"); `OPS/infra/client/CadastroServiceClient.java:114-124` | Validação de referências no cadastro ao criar contrato e revisão | Corrigido na v3, não revalidado pelo VALIDATOR |
| V07 | EXISTE | `cadastro-service/.../domain/Estabelecimento.java:33`; `Pedido.java:67-69`; `CadastroServiceClient.java:228-233` | Nenhum ajuste: coluna já era opcional | — |
| V08 | EXISTE DIFERENTE | `LB/cadastro/cadastro-schema-009.yaml:6,23` e `cadastro-schema-018.yaml:19`; `CadastroServiceClient.java:280-283`; `EmissaoFaturamentoService.java:193-197` | `servico_id` → `produto_id` | — |
| V09 | EXISTE | `LB/db.changelog-master.yaml:1-443`; `LB/auth/auth-schema-025.yaml`; `LB/migracao/migracao-schema-001.yaml:13-16` | Nome do changelog, `dbms`, `rollback` e include no master | — |
| V10 | EXISTE | `CONST:1208` (`EXPORT_SCHEMAS` fixa); `migracao-service/.../services/ExportCatalogService.java:30-57` (tabelas descobertas por `information_schema`) | `EXPORT_SCHEMAS` no Sprint 1 | — |
| V11 | EXISTE DIFERENTE | `CONST:982-984,1158-1159`; `OPS/infra/config/KafkaProducerConfig.java:25-35`; `OPS/infra/kafka/PedidoEventProducer.java:157-193`; `billing-service/.../infra/config/KafkaConsumerConfig.java:40-43` | Payload em `snake_case`, tópico em `Constants`. `send(...).get()` não aplicado: o módulo não publica evento de negócio no MVP | — |
| V12 | EXISTE DIFERENTE | `EMI/infra/kafka/OutboxPublisherJob.java:40-56`; `EMI/domain/OutboxEvento.java` | **Consequência de V15:** `publicado_em` removido; `nfse_status` é a fila. O parecer permitia manter, mas a coluna ficaria sem uso | — |
| V13 | NÃO EXISTE | Busca `approval\|aprovacao_regra\|alcada` em `src/main` de todos os serviços, `common` e changelogs: nada. Só `spec/financeiro/Fin.md:773-819` (schema `financeiro`, ids `BIGSERIAL`) | `approval_request_id` removido; `RECEITA_REVISAO_APROVAR` e rotas aprovar/reprovar; P06 sem limite por valor | — |
| V14 | NÃO EXISTE | Busca `plano_contas\|conta_contabil\|lancamento_contabil` e schema `financeiro`/`contabil` em `src/main` e changelogs: nada; `LB/init/000-initial-schemas.yaml:15-17` cria `financeiro` vazio. DRE: home com dados mockados (`Angular/erp-front-end-web/src/app/pages/home/home.html:178`) | Integração futura com `contabil.lancamento` na seção 13 | — |
| V15 | EXISTE DIFERENTE | `EMI/api/controllers/DocumentoFiscalController.java:42-72`; `EMI/api/dto/NfseRequestDTO.java:22-31,56-76`; `EMI/services/documento/DocumentoFiscalEventoPayload.java:13-23`; `CONST:484`; `OPS/infra/client/EmissaoFiscalClient.java:63-77` | REST após commit, `documento_fiscal_id`, consumo de `emissao.documento.evento`. `receita.documento.emitido` fica só como contrato, sem publicação no MVP, por não ter consumidor | — |
| V16 | NÃO EXISTE | Busca `contas_receber\|titulo_receber` em `src/main` e changelogs: nada. `venda.pedido.faturado` carrega parcelas (`PedidoEventProducer.java:179-193`) sem consumidor | Justificativa de "AR local" retirada da seção 2; baixa manual mantida | — |
| V17 | EXISTE | `common/.../api/dto/AuditEventDTO.java`; `CONST:132` (`audit.events`); `PedidoEventProducer.java:99-108`; `auth-service/.../api/controllers/AuditConsumer.java:28-39` | `audit.events`, ações em `Constants`, `SYSTEM_ACTOR_ID` | — |
| V18 | EXISTE DIFERENTE | `gateway/src/main/resources/application.yml:25-32`; `gateway/.../security/SecurityFilter.java:53-73`; `OPS/api/controllers/PedidoController.java:46` (`/api/v1/...`) | Prefixo `/api/v1/receita/**` e predicado no gateway | — |
| V19 | EXISTE DIFERENTE | `LB/auth/auth-schema-018.yaml:17-31`; `auth-schema-025.yaml` (colunas `code, domain, description, scope`; `ON CONFLICT`; grant ao `PROPRIETARIO`); `auth-service/.../TenantOwnerBootstrapService.java:67` | `_LER` → `_VISUALIZAR`; `auth-schema-026` com concessão ao `PROPRIETARIO` | — |
| V20 | EXISTE DIFERENTE | `billing-service/.../infra/redis/DistributedLockService.java` | Lock distribuído dispensado | — |
| V21 | EXISTE | `Angular/erp-front-end-web/src/app/pages/{vendas,compras,estoque}`; `app.routes.ts:34-220`; `environment.prod.ts:4` | Padrão de tela citado na seção 8 | — |
| V22 | EXISTE DIFERENTE | `fiscal-service/.../api/controllers/MotorFiscalController.java` (`POST /fiscal/calcular`, `/calcular-documento`); `.../dto/MotorFiscalRequest.java`; `OPS/infra/client/FiscalServiceClient.java:96`; `DocumentoFiscalService.java:38`; `EmissaoFaturamentoService.java:204-212,231` | 9.2: o operacoes calcula o ISS pelo fiscal-service antes de pedir a nota | Corrigido na v3, não revalidado pelo VALIDATOR |
| V23 | NÃO EXISTE | Sem schema/tabela `receita`, `contrato` ou rota `/receita` em `src/main` e changelogs. `documento` já nomeia o documento fiscal (`EMI/domain/DocumentoFiscal.java`, coluna `documento` = tipo); "Receita" na UI = Receita Federal | Cuidado com nomes registrado na seção 11 | — |
| V24 | EXISTE | `common/.../exception/handlers/GlobalExceptionHandler.java:160-183`; `CONST`; `operacoes-service/pom.xml:20,189-212` | 409 em vez de violação de UNIQUE; cobertura de 70% | — |
| V25 | EXISTE DIFERENTE | `DocumentoFiscalService.java:106-122`; `EMI/domain/IdempotencyKey.java` | 409 quando a mesma chave vem com outro corpo | — |
| D01 | EXISTE | `pom.xml`; `OPS/services/vendas`, `OPS/repository/compras` | Organização em camada/domínio | — |
| D02 | EXISTE | `KafkaBillingProducerService.java:25-70` | Sem ajuste pedido | — |
| D03 | EXISTE | sem GL no código (V14) | Sem ajuste pedido | — |
| D04 | EXISTE | sem dependência | Sem ajuste pedido | — |
| D05 | EXISTE | sem dependência | Sem ajuste pedido | — |
| D06 | EXISTE DIFERENTE | busca por trigger/função em `LB`: nada | Trigger mantido; Testcontainers no Sprint 1 | — |
| D07 | EXISTE | sem dependência | Sem ajuste pedido | — |
| D08 | EXISTE | `EmissaoFaturamentoService.java:212` (`HALF_UP`) | Sem ajuste pedido | — |
| D09 | EXISTE | `billing-service/.../infra/redis/WebhookIdempotencyService.java` (javadoc: barreira definitiva é o UNIQUE) | Sem ajuste pedido | — |
| D10 | EXISTE | sem dependência | Sem ajuste pedido | — |
| D11 | EXISTE | sem dependência | Sem ajuste pedido | — |
| D12 | EXISTE DIFERENTE | `OutboxPublisherJob.java:40-56` | **Consequência de V15:** `publicado_em` removido; `nfse_status` é a fila. O parecer permitia manter, mas a coluna ficaria sem uso | — |
| D13 | EXISTE | `OPS/domain/estoque/FechamentoEstoque.java` (precedente de fechamento) | Sem ajuste pedido | — |
| D14 | EXISTE | `compose.prod.yaml:8` (`-Xmx320m`) | Heap real de 320 MB | — |
| D15 | NÃO EXISTE | ver V15 e V22 | REST após commit, `documento_fiscal_id`, consumo de `emissao.documento.evento`. `receita.documento.emitido` fica só como contrato, sem publicação no MVP, por não ter consumidor | — |
| D16 | EXISTE | sem GL (V14) | Sem ajuste pedido | — |
| D17 | EXISTE | `Pedido.java:89-91,118-131`; `EmissaoFaturamentoService.java:203,231` | Sem ajuste pedido | — |
| D18 | NÃO EXISTE | ver V13 | `approval_request_id` removido; `RECEITA_REVISAO_APROVAR` e rotas aprovar/reprovar; P06 sem limite por valor | — |
| D19 | EXISTE | `ExportCatalogService.java:42-51` | Sem ajuste pedido | — |
| A01 | Achado novo: Jobs presumem infraestrutura que o operacoes não tem: sem `@EnableScheduling`/`@Scheduled`; chamadas internas exigem `X-User-Id` e os clients fazem `userId.toString()` (nulo estoura) | `OPS/OperacoesServiceApplication.java:8-10`; `CadastroServiceClient.java:285-289`; `OPS/infra/filter/InternalRequestFilter.java` | `@EnableScheduling` no Sprint 2; `SYSTEM_ACTOR_ID` nas chamadas internas | — |
| A02 | Achado novo: Plano consome eventos, mas o operacoes só produz: sem `@KafkaListener`, config de consumer ou DLT | busca em `OPS`; `OPS/infra/config/KafkaProducerConfig.java` | Consumer com DLT no Sprint 5 | — |
| A03 | Achado novo: Um `INV` com várias obrigações de códigos de serviço diferentes **não cabe em uma NFS-e** | `EmissaoFaturamentoService.java:162-165,207-209` (falha explícita) | Um documento por código de serviço; coluna `codigo_servico` em `obrigacao`; P09 | Corrigido na v3, não revalidado pelo VALIDATOR |
| A04 | Achado novo: Testes "com PostgreSQL real" não têm suporte no módulo: só H2, sem Testcontainers; índices parciais, `JSONB` e trigger não rodam no H2 | `operacoes-service/pom.xml:105-129` (há Testcontainers em auth, billing, cadastro e partner) | Trigger mantido; Testcontainers no Sprint 1 | — |
| A05 | Achado novo: Ciclo da NFS-e divergente: não há endpoint de reenvio nem substituição; mesma `Idempotency-Key` devolve o mesmo documento (409 se o corpo mudar); recusa de cancelamento **não gera evento** (nota segue `AUTORIZADA` com `ultimo_erro`); `nfse_status` não tem `CANCELADA` nem `ERRO` | `DocumentoFiscalService.java:106-122`; `EmissaoNfseService.java:137-153,221-227`; `EMI/domain/StatusDocumentoFiscal.java:38-47` | Chave `documentoId` + `tentativa`; cancelamento por REST com conferência; `ERRO` e `CANCELADA` em `nfse_status`; tabela de situações em 9.2. `nfse_referencia` removida: `documento_fiscal_id` a substitui | Corrigido na v3, não revalidado pelo VALIDATOR |
| A06 | Achado novo: O O2C já fatura serviço e emite NFS-e pelo pedido; essa receita não passa pelo módulo (relatório parcial e risco de faturar duas vezes o mesmo serviço) | `EmissaoFaturamentoService.java:79-95`; `OPS/api/controllers/PedidoController.java:139` | Escopo "só contratos" nas seções 2, 8, 12 e 13; P10 | — |
| A07 | Achado novo: Possível problema **pré-existente** no gateway em produção: `application-prod.properties` redefine `routes[0..1]`; no Spring Boot a lista do profile substitui a base, deixando sem rota o operacoes. PENDENTE (não executado) | `gateway/src/main/resources/application-prod.properties:7-15`; `compose.prod.yaml:19` | Risco e checagem antes do deploy; continua PENDENTE | Confirmado por leitura: corrigir antes do deploy |
| A08 | Achado novo: `Idempotency-Key` não está nos headers CORS permitidos (afeta só o dev cross-origin 4200→8090; produção usa `/gw`) | `gateway/.../security/config/CorsConfig.java:22-34`; `application-prod.properties:19`; `environment.ts:3` | `Idempotency-Key` no CORS, Sprint 1 | — |
| A09 | Achado novo: Hook `pre-push` não inclui o `operacoes-service` em `SERVICES_ALL` (pré-existente) | `.githooks/pre-push:7` | Não aplicado: é do repositório, não do plano | — |

---

## Registro da rodada 2 (achados sobre a v2)

## PENDENTES resolvidos no código

| Pendente | Resposta | Evidência |
|---|---|---|
| Tipo de `created_by` | `uuid` | `LB/vendas/vendas-schema-001.yaml:133-140` |
| Rota do `GET` | `GET /emissao/documentos/{id}` (sem `@PreAuthorize`; exige os headers internos e o tenant). Devolve `id, documento, serie, numero, status, chaveAcesso, mensagem, protocolo, ultimaMensagemSefaz` | `DocumentoFiscalController.java:80-83`; `EMI/api/dto/DocumentoFiscalResponseDTO.java` |
| Status do emissor → `nfse_status` | `RASCUNHO`, `ASSINADO`, `TRANSMITIDO`, `CONTINGENCIA` → `SOLICITADA`; `AUTORIZADO` → `AUTORIZADA`; `REJEITADO`, `DENEGADO` → `REJEITADA`; `ERRO`, `INUTILIZADO` → `ERRO`; `CANCELADO` → `CANCELADA` | `EMI/domain/StatusDocumentoFiscal.java:23-47` |
| Recusa de cancelamento no `GET` | `AUTORIZADO` com `mensagem` preenchida = recusado; com `mensagem` nula = ainda pendente | `EMI/services/documento/EmissaoNfseService.java:143-148,221-227` |
| A07 (gateway em prod) | **Confirmado por leitura, não executado.** O compose liga o profile `prod` também no gateway; `application-prod.properties` redefine a lista `routes`, que substitui a do `application.yml`. Sobram só auth e cadastro (`/cadastro/**`), ambos apontando para `localhost`, o que não funciona entre containers. Ou seja, o problema é **pré-existente e atinge todas as rotas**, não só o módulo | `compose.prod.yaml:19,98-103`; `gateway/src/main/resources/application-prod.properties:7-15`; `application.yml:8-45` |

## Problemas novos introduzidos pela v2

| ID | Problema | Evidência | Ajuste restante | Classe |
|---|---|---|---|---|
| N1 | Agrupar documentos por `codigo_servico` (LC 116) não garante uma NFS-e: o que não pode divergir é `codigo_tributacao_nacional` (6 dígitos, não derivável de `codigo_servico`) e `nbs` | `OPS/services/vendas/EmissaoFaturamentoService.java:195-209`; `LB/cadastro/cadastro-schema-018.yaml:6-19` | `obrigacao`: copiar `codigo_tributacao_nacional` e `nbs` (no lugar de, ou além de, `codigo_servico`); agrupar pelo par; ajustar 6.2 passo 5, 9.2 e P09. Toca o DDL do Sprint 1 | IMPORTANTE |
| N2 | Reenvio liberado em `ERRO` com chave nova pode **duplicar a NFS-e**: o emissor vai para `ERRO` depois de esgotar tentativas sem resposta do provedor, quando a nota pode ter sido autorizada. Nesse caso o `GET` não prova o contrário | `EmissaoNfseService.java:231-235,279-297`; `CONST:604` | `ERRO` com documento já criado no emissor → `ACAO_MANUAL` (conferir no provedor antes). Reenvio automático só em `REJEITADA`, ou em `ERRO` sem `documento_fiscal_id` | IMPORTANTE |
| N3 | `POST /api/v1/interno/referencias/validar` **não valida estabelecimento** | `cadastro-service/.../api/dto/ReferenciasDTO.java`; o caminho existente é `GET /api/v1/estabelecimentos/proprio?estabelecimentoId=` (`OPS/infra/client/CadastroServiceClient.java:375-394`) | Seção 5: citar os dois | IMPORTANTE (Sprint 1) |
| N4 | 9.2 não se sustenta "pelo client existente": `calcularItem` recebe `PedidoItem` (vendas) e não envia flags de retenção, então não devolve retenções. Faltam também na lista de passos as chamadas ao cadastro (emitente, destinatário, produto) que o `NfseRequest` exige | `FiscalServiceClient.java:66-69,124-131`; `EmissaoFaturamentoService.java:166-233` | Declarar método novo no client (sem depender de `domain/vendas`), listar as chamadas ao cadastro e tirar "retenções" do passo 2 (ou marcar como não coberto) | IMPORTANTE (Sprint 5) |
| N5 | A rotina envia todo `NAO_SOLICITADA`, sem filtrar `tipo`: um CM seria emitido como nota nova. O CM em cancelamento não pode repetir o `documento_fiscal_id` (índice único), então a conferência tem de ir pelo documento original | DDL v2 (`ix_documento_fila_nfse`, `ux_documento_fiscal`); seção 7 | Emissão só para `tipo='INV'`; CM é acompanhado por `documento_original_id` | MENOR |
| N6 | O cancelamento exige `motivo` de 15 a 255 caracteres; `revisao.motivo` é opcional e vai até 500 | `CONST:521-522`; `EmissaoNfseService.java:139-142` | Exigir o motivo nesse intervalo quando a revisão cancelar nota (ou usar texto padrão) | MENOR |

DDL (`BIGINT`, colunas de auditoria, índices parciais, SQL do fechamento), permissões (`auth-schema-026`), payloads e ordem dos sprints: sem outro conflito encontrado por leitura.
