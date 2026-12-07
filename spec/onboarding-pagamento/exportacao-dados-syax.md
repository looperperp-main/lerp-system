# Exportação de Dados — SYAX ERP

**Status:** Draft técnico
**Autor:** Vitor
**Última atualização:** 22 de novembro de 2026
**Documento relacionado:** `migracao-dados-syax.md`; telas e UX do portal em `exportacao-importacao-front.md` A única exceção é o download por token de posse do tenant em encerramento, que roda em rota pública e resolve o tenant pelo próprio batch (seções 5.5 e 10.1).
**Serviço:** `migracao-service` (mesmo serviço do doc de import — novo, fora do MVP inicial). Registra no Eureka e fica atrás do gateway sob o prefixo `/migracao/**` — reusa validação de JWT e resolução de tenant (`SecurityUtils`) dos demais serviços, não reimplementa auth do zero.
**Infra alvo:** OCI (produção do SYAX), não VPS/Hostgator — sem dependência de bucket/object storage; o serviço roda em container (pipeline Docker/Jenkins dos demais), não systemd standalone. A decisão de disco local (vs. S3) continua valendo: no OCI vira volume Docker nomeado `syax_exports` montado em `/var/syax/exports`; localmente cai no temp dir. O único delta é o valor de `SYAX_EXPORT_DIR`. As referências a VPS/systemd/cron da seção 12 estão defasadas por isso.

**Paridade dev/produção:** o único delta entre rodar local (máquina de desenvolvimento Windows ou Linux) e rodar no OCI é o **valor de uma variável de ambiente** — `SYAX_EXPORT_DIR`. Não existe código condicional por sistema operacional em lugar nenhum deste pipeline; ver seção 12.0.

**Desvios da implementação (11 de outubro de 2026), vencem sobre o texto abaixo:**
- `tenant_id` é `BIGINT` (o tenant do SYAX é `Long`), não UUID; `requested_by`/`actor_id` seguem UUID. `export_audit_log` não tem FK para `export_batch` (um `DOWNLOAD_DENIED` com token inexistente também precisa deixar rastro).
- Colunas extras em `export_batch`: `format` (XLSX/CSV), `table_counts`, `failure_reason`, `started_at`. `file_paths` guarda caminho **relativo** ao `syax.export.base-dir`.
- O escopo não é uma lista fixa de `entity_type`: o catálogo é **descoberto do `information_schema`** dos schemas `cadastros`, `compras`, `emissao`, `estoque` e `vendas` (tabela com `tenant_id`, ou filha com FK única para uma que tenha), menos a lista de exclusão em `Constants` (`certificado_digital`, `idempotency_key`, `outbox_evento`, `configuracao_nfse`, `credenciamento_sefaz`). Tabela nova entra sozinha; tabela ausente no banco não quebra o export. Um arquivo por tabela, nomeado `schema.tabela`.
- O `fields` do metadata vem das colunas reais da tabela, e não de `canonical_schema_field` (que só cobre `CUSTOMER`/`PRODUCT` do import). Reimportar dado exportado só funciona para essas duas entidades (§8.1 ampliada: a assimetria export × import é maior que `GL_ENTRY`).
- Permissões `MIGRACAO_EXPORTAR` / `MIGRACAO_IMPORTAR` (seed em `migracao-schema-002.yaml`). Rotas: `POST/GET /migracao/exports`, `GET /migracao/exports/catalogo`, `/{id}`, `/{id}/status`.

**Alertas e métricas do export (22 de novembro de 2026) — escritos, NÃO testados:** o "alerta interno" é `log.error`/`log.warn` com prefixo `ALERTA` (vai para o Loki) mais métrica Micrometer; ainda não há canal de Slack nem de CS. (1) pedido → `READY` acima de 15 min conta `export_alerta_total{tipo=lento}` e loga; o tempo vira o timer `export_pronto_apos_pedido_segundos` (p50/p95). (2) `FAILED` definitivo (erro de regra, 3ª tentativa esgotada ou timeout na última tentativa) conta `export_alerta_total{tipo=falha_definitiva}` e loga; nesse último caso o diretório parcial também é apagado. (3) export com `reason=CANCELLATION` loga `ALERTA CS` no pedido, sem atrasar o export; o canal real do CS (fila interna ou e-mail) é decisão pendente.

**Fatias 3 (e-mails) e 4 (download de posse), 12 de outubro de 2026 — escritas, NÃO testadas até o usuário rodar `verify` e o Liquibase (`migracao-011`):**
- **E-mail sai pelo `auth-service`.** O `migracao-service` não tem SMTP nem usuários: publica em `migracao.email.notification` (`EXPORT_PRONTO` e `EXPORT_EXPIRA_EM_BREVE`) só o **id do usuário** e o `tenantId`; o `EmailConsumerService` do `auth-service` busca o endereço **cadastrado** na conta. É assim que a salvaguarda nº 2 da §10.1 (nunca um e-mail informado no pedido) fica garantida por construção. Publicação é at-most-once e nunca derruba a geração do export: falha vira log + métrica `export_email_total{resultado=falha}`.
- **Aviso de 24 h** (`ExportMaintenanceService.avisarExpiracao`, de hora em hora): só para export `READY` ainda não baixado (quem baixou já tem o arquivo). A coluna `export_batch.expiry_notice_sent_at` é reservada por UPDATE condicional **antes** do envio, então duas instâncias nunca avisam em dobro (preço: aviso perdido se a publicação falhar logo depois). A parte da §6.1/§7 já feita antes (expiração às 03:00, timeout de 30 min, 3 tentativas) não mudou.
- **Download de posse:** `GET /migracao/exports/posse/{token}`, rota **pública no gateway** (`PUBLIC_PREFIXES`). O gateway entrega o IP real em `X-Client-Ip` (header protegido: o que o cliente mandar é descartado; `X-Forwarded-For` só vale vindo de `gateway.trusted-proxies`, a mesma regra do rate limit, agora no `ClientIpResolver`). O `InternalRequestFilter` exige o segredo interno mas não o `X-User-Id` nessa rota, e o controller a libera com `@PreAuthorize("permitAll()")`.
- **Só vale para `reason=CANCELLATION`.** Qualquer outro export acessado por essa rota responde 404 e grava `DOWNLOAD_DENIED` com o IP. Token inexistente **neste link público** responde 404 só com log e IP (sem sessão não há tenant para atribuir a linha de auditoria); no download **autenticado** o tenant de quem chamou é conhecido, então ali o token inexistente e o export expirado ou fora de `READY`/`DOWNLOADED` também gravam `DOWNLOAD_DENIED` (sem `export_batch_id`, no caso do token inexistente). Todo acesso válido grava `DOWNLOADED` com `actor_id` nulo e `ip_address` (`export_audit_log` ganhou a coluna, `VARCHAR(45)`).
- **Desvio da §10.1:** o link de posse vai no e-mail de **"pronto"** e no de **24 h** só para export de cancelamento; os demais e-mails abrem a tela logada. O e-mail vai para o solicitante (`requested_by`), mas **não** foi implementado o gatilho "tenant entra em processo de encerramento" (só o `reason`), porque o fluxo de encerramento do tenant não existe no `auth-service`.
- **Gaps:** a tela pública `/dados/posse/:token` do front (§3.4 do doc de front) não existe; `SYAX_PUBLIC_BASE_URL` precisa apontar para a URL pública do gateway no OCI (default `http://localhost:8090`); `app.client-portal-url` do `auth-service` precisa estar certo no OCI; `gateway.trusted-proxies` vazio faz o IP gravado ser o do proxy, não o do cliente; nenhum teste de integração cobre o fluxo ponta a ponta (gateway → migracao-service → Kafka → auth-service).

---

## 1. Objetivo

Definir o pipeline de exportação de dados para tenants do SYAX, garantindo portabilidade completa do dado bruto (alinhado ao Art. 18 da LGPD) sem depender de intervenção manual, ao mesmo tempo em que preserva como diferencial competitivo legítimo tudo que é trabalho de engenharia construído em cima do dado (integrações, configuração, visões agregadas).

## 2. Princípio de design

**Dado bruto sempre exporta, sempre self-service, sempre completo.** Não existe trilha de exceção aqui — ao contrário do import, a exportação não pode ter um caminho "concierge" que atrase ou condicione a entrega, sob risco de configurar prática abusiva de retenção de dado.

O que legitimamente fica de fora da exportação não é decisão técnica de dificultar acesso — é escopo: relatórios consolidados prontos, dashboards, regras de automação parametrizadas e histórico de auditoria formatado são *produto*, não *dado do cliente*. Essa linha precisa estar documentada e comunicável ao cliente, não implícita.

## 3. Escopo

- **Dentro do escopo:** export self-service de todas as entidades transacionais e cadastrais (mesmas entidades do MVP de import: Plano de Contas, Clientes/Fornecedores, Produtos, Saldos, e adicionalmente Lançamentos/Transações acumuladas), em formato documentado e reimportável.
- **Fora do escopo:** export de dashboards/relatórios consolidados como artefato pronto, export de regras de automação/workflow configuradas, export de logs de auditoria em formato de apresentação (dado bruto de auditoria em si exporta; a formatação não).

## 4. Visão geral da arquitetura

```mermaid
flowchart TD
    A[Cliente solicita export] --> B[Seleciona entidades e período]
    B --> C[Job assíncrono de extração]
    C --> D[Gera arquivo por entidade - mesmo schema do template de import]
    D --> E[Grava em disco local da instância OCI - /var/syax/exports/tenant_id/batch_id/]
    E --> F[Cliente recebe token de download self-service]
    F --> G{Cliente confirma recebimento?}
    G -->|Não faz nada| H[Arquivo expira em 7 dias - job de limpeza local]
    G -->|Baixa| I[Log de export registrado para auditoria]
```

**Decisão de infra:** armazenamento é disco local da própria instância OCI, não object storage (OCI Object Storage/S3/GCS). Numa instância Compute single-node, isso elimina uma dependência externa inteira sem perder nenhuma capacidade — o "link temporário" vira um token validado pelo próprio backend, e o "lifecycle policy do bucket" vira um `@Scheduled` job. Ver seção 12 para detalhes de infra e o cenário em que valeria migrar para OCI Object Storage.

`/var/syax/exports/...` aparece neste documento como o valor **de produção** de `syax.export.base-dir` (seção 12.0), nunca como caminho fixo em código. Em desenvolvimento o mesmo pipeline grava sob o temp dir da máquina, e nos testes sob um `@TempDir`.

**"Job assíncrono" e "fila assíncrona" no fluxograma acima são `@Async` do Spring, não um broker externo** — mesmo modelo do import (`migracao-dados-syax.md`, seção 3.2), pelo mesmo motivo: extração roda dentro do próprio `migracao-service`, sem consumidor externo do evento. `Q` no diagrama é o `TaskExecutor` interno do serviço, não uma fila de mensageria.

## 5. Modelo de dados — jobs de export

O pipeline de export **não espelha** `import_batch`/`raw_import_row` — a semelhança é só de nome. `raw_import_row` é uma **staging table**: guarda o dado do cliente em trânsito, com validação por linha e estado próprio antes de virar dado real. O export não tem staging nenhum: a extração vai direto do dado transacional (que já é válido, é o próprio sistema) para o arquivo final. E `export_audit_log` não é o equivalente de `raw_import_row` — é um **log de eventos**, coisa que o import não tem nem precisa (ver `migracao-dados-syax.md`, seção 4.2).

**O DDL abaixo é referência de modelagem, não o artefato de migração.** As duas tabelas nascem no schema `migracao` via changeset no `liquibase-service` (`src/main/resources/db/changelog/migracao/migracao-schema-001.yaml`, incluído no `db.changelog-master.yaml`), como todo o resto do schema do projeto — `ddl-auto` fica em `validate` e nenhum `CREATE TABLE` roda a partir do serviço. O schema `migracao` precisa ser adicionado ao `init/000-initial-schemas.yaml` antes do primeiro changeset.

```sql
-- schema: migracao
CREATE TABLE export_batch (
    id              UUID PRIMARY KEY,
    tenant_id       UUID NOT NULL,
    requested_by    UUID NOT NULL,          -- user_id de quem solicitou
    scope           JSONB NOT NULL,          -- {"entities": ["CUSTOMER","PRODUCT","GL_ENTRY"], "date_from":..., "date_to":...}
    scope_hash      CHAR(64) NOT NULL,       -- SHA-256 do scope normalizado; base do dedupe (5.2)
    schema_version  VARCHAR(10) NOT NULL DEFAULT '1.0',
    status          VARCHAR(20) NOT NULL DEFAULT 'REQUESTED', -- REQUESTED, PROCESSING, READY, DOWNLOADED, EXPIRED, FAILED
    file_paths      JSONB,                   -- {"CUSTOMER": "/var/syax/exports/{tenant_id}/{batch_id}/customer.xlsx", ...}
    total_bytes     BIGINT,                  -- soma em bytes dos arquivos gerados; medido na geração (ver 5.4)
    download_token  VARCHAR(64) UNIQUE,      -- token opaco exposto ao cliente; nunca o path real (ver 5.3)
    attempt_count   SMALLINT NOT NULL DEFAULT 0, -- tentativas de extração; teto de 3 (ver seção 6)
    reason          VARCHAR(50),             -- 'ROUTINE_BACKUP', 'CANCELLATION', 'AUDIT', 'OTHER' - opcional, não bloqueante
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    ready_at        TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ,             -- ready_at + 7 dias (configurável, ver 5.1)
    downloaded_at   TIMESTAMPTZ
);

CREATE INDEX idx_export_batch_tenant ON export_batch (tenant_id, status);
CREATE INDEX idx_export_batch_dedupe ON export_batch (tenant_id, scope_hash, status);
```

```sql
CREATE TABLE export_audit_log (
    id              BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    export_batch_id UUID NOT NULL REFERENCES export_batch(id),
    tenant_id       UUID NOT NULL,
    action          VARCHAR(30) NOT NULL,    -- REQUESTED, GENERATED, DOWNLOADED, DOWNLOAD_DENIED, EXPIRED
    actor_id        UUID,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

`reason` é opcional e não deve nunca ser obrigatório ou bloquear a geração do export — pedir justificativa para o cliente exportar o próprio dado é, por si só, fricção que pega mal e não tem função técnica real. Serve só para métricas internas (ex: quantos exports são motivados por cancelamento vs. rotina).

### 5.1 Assimetria proposital com o modelo de import

`export_batch` é **multi-entidade** (`scope.entities` é um array); `import_batch` é **mono-entidade**. Isso é deliberado — a tabela comparativa e a justificativa estão em `migracao-dados-syax.md`, seção 4.1. Resumo: no import cada entidade tem template, mapeamento, validação e ordem de promoção próprios, e um batch multi-entidade teria estado ambíguo (metade `DONE`, metade `AWAITING_FIX`); no export não existe falha parcial nem validação, então agrupar N entidades num pedido só reduz cliques sem custo.

### 5.2 Expiração, período default e dedupe

- **Expiração:** `expires_at = ready_at + 7 dias`, configurável via `syax.export.retention-days` (default 7). Sete dias é o mesmo valor do lifecycle do bucket na alternativa OCI Object Storage (seção 12.3) — manter os dois iguais evita que a política mude de significado se um dia migrar de disco local para object storage.
- **Período default:** `date_from`/`date_to` omitidos no `scope` significam **todo o histórico do tenant**. Export de dado bruto tem que ser completo por default; obrigar o cliente a adivinhar um período para não receber dado parcial é o tipo de pegadinha que a seção 2 rejeita.
- **Dedupe:** antes de criar um novo batch, `POST /exports` procura por `(tenant_id, scope_hash, status=READY, expires_at > now())`. Se existe, retorna o batch existente em vez de gerar de novo. `scope_hash` é o SHA-256 do `scope` normalizado (entidades ordenadas, datas resolvidas para o default). Evita que um duplo clique ou um cliente ansioso gere N cópias idênticas do mesmo dump ocupando disco.

### 5.3 `download_token` — geração e modelo de autorização

**Decisão:**

- **Geração:** 32 bytes de `java.security.SecureRandom` codificados em Base64 URL-safe sem padding (43 caracteres). Nunca UUID — UUIDv1/v7 carregam tempo e são parcialmente previsíveis, e UUIDv4 tem menos entropia do que custa gerar o certo aqui.
- **Coluna `UNIQUE`**, e colisão (praticamente impossível, mas) tratada como erro de geração, com retry.
- **Autorização — o token NÃO é a credencial:** `GET /exports/download/{token}` continua exigindo **sessão autenticada do tenant**. O token serve para (a) não expor o path real em disco e (b) ser um segundo fator de escopo — o backend valida que o `tenant_id` do batch é o mesmo do `SecurityContext` da sessão. Token válido com sessão de outro tenant é 404, não 403 (não confirma a existência do batch).
- **Exceção documentada:** o único caso em que o token vira credencial de posse por si só é o do tenant em encerramento — ver seção 10.1.
- **Auditoria:** toda tentativa de download com token inválido, expirado ou de outro tenant gera linha em `export_audit_log` com `action='DOWNLOAD_DENIED'`. É o sinal que denuncia enumeração de token.

**Razão:** um link de posse pura sem sessão é o modelo de menor atrito, mas transforma qualquer vazamento de URL (histórico de navegador, log de proxy, e-mail encaminhado) em vazamento do dump completo do tenant — e o dump contém CPF/CNPJ de terceiros. Exigir sessão devolve o custo de segurança para onde ele é barato (o cliente já está logado quando pede o export) sem tirar nada da promessa de self-service.

### 5.4 `total_bytes` — consumo de disco por tenant

**Decisão:** ao terminar a extração, o job grava em `total_bytes` a soma em bytes dos arquivos que acabou de gerar (`Files.size()` de cada path em `file_paths`), no mesmo `UPDATE` que marca `READY`. Nunca é recalculado depois — o arquivo não muda, e medir de novo só introduz divergência.

Com isso, o consumo de disco de um tenant é uma pergunta de banco, não de filesystem:

```sql
SELECT tenant_id, sum(total_bytes) AS bytes_em_disco
FROM export_batch
WHERE status IN ('READY', 'DOWNLOADED')
GROUP BY tenant_id;
```

**O filtro de status é a parte que importa:** batch `EXPIRED` já teve os arquivos apagados pelo job de limpeza (seção 12.1) e `FAILED` pode nunca ter gravado nada — somar tudo indiscriminadamente reporta como ocupado um espaço que foi liberado há semanas. `total_bytes` é preservado no batch expirado de propósito: serve de histórico de volume exportado (métrica de produto), não de ocupação atual.

**Por que medir na geração e não varrer o disco:** um `du -sh` por tenant ou um `ListObjects` por prefixo (no cenário da seção 12.3) é I/O proporcional ao número de arquivos, disparado toda vez que alguém abre a tela — e no caso do object storage, chamada de API paga e sujeita a rate limit. O tamanho já está na mão no momento em que o arquivo é escrito; não gravá-lo ali é jogar fora a informação para depois pagar caro por ela.

Esse valor é o insumo do painel de consumo por tenant do portal admin (`modelo-de-planos.md`, seção 7). O lado do **banco de dados** (linhas/bytes por `tenant_id` nas tabelas transacionais) não é coberto por este documento — depende de snapshot periódico próprio, já que em schema compartilhado não existe métrica nativa por tenant.

### 5.5 Exposição no gateway

Os endpoints deste documento aparecem em forma curta (`POST /exports`, `GET /exports/download/{token}`) por legibilidade. **O path real é prefixado por serviço**, como todos os demais do monorepo: o `gateway` roteia por prefixo (`/auth/**`, `/partner/**`, `/billing/**`, `/fiscal/**`, e `/api/**` para o `cadastro-service`), então um `/exports` sem prefixo não casa com predicate nenhum e morre em 404 antes de chegar ao serviço.

```yaml
# gateway/src/main/resources/application.yml
- id: migracao-service
  uri: lb://migracao-service
  predicates:
    - Path=/migracao/**
```

Isso dá `POST /migracao/exports` e `GET /migracao/exports/download/{token}`.

**Dois modos de autorização, dois caminhos no `SecurityFilter`:**

| Caminho | Filtro do gateway | Como o serviço resolve o tenant |
|---|---|---|
| Fluxo normal (seção 5.3) — sessão autenticada | JWT validado, headers `X-Tenant-Id`/`X-Is-Owner` injetados | `SecurityUtils.getCurrentTenantId()`, como os demais serviços |
| Tenant em encerramento (seção 10.1) — token de posse | entrada em `PUBLIC_PREFIXES`: `/migracao/exports/download/` | **pelo próprio `export_batch`**, via `download_token` |

O segundo caminho tem uma consequência que precisa estar explícita: em rota pública o gateway injeta apenas `X-Internal-Secret`, **nunca** `X-Tenant-Id` — não há JWT de onde extrair o tenant. Logo o endpoint de download não pode depender de `SecurityUtils`; ele carrega o batch pelo token e usa o `tenant_id` da própria linha. No fluxo autenticado, os dois são comparados (token e sessão precisam apontar para o mesmo tenant, sob pena de 404, conforme 5.3).

O prefixo em `PUBLIC_PREFIXES` termina em `/` de propósito, seguindo a convenção já usada em `/partner/api/v1/partners/cnpj/` — sem a barra terminal, qualquer rota futura que só compartilhe o prefixo (`/migracao/exports/download-all`, por exemplo) entraria pública por acidente.

## 6. Estados do batch de export

```mermaid
stateDiagram-v2
    [*] --> REQUESTED
    REQUESTED --> PROCESSING
    PROCESSING --> READY
    PROCESSING --> FAILED: erro na extração ou timeout de 30min
    READY --> DOWNLOADED: cliente baixa
    READY --> EXPIRED: 7 dias sem download
    DOWNLOADED --> EXPIRED: 7 dias - arquivo removido pela retenção
    FAILED --> REQUESTED: retry automático (attempt_count < 3)
    FAILED --> [*]: attempt_count = 3 - exige intervenção manual
    EXPIRED --> [*]
```

**Teto de retentativa:** cada transição `FAILED --> REQUESTED` incrementa `attempt_count`. Ao chegar em 3, o batch para em `FAILED` definitivo e dispara alerta interno — o cliente vê "falha ao gerar, já avisamos o time" em vez de um spinner que nunca resolve. Retry automático sem teto contra um erro determinístico (dado corrompido, disco cheio) roda para sempre e consome a instância inteira.

**Retenção depois do download:** `DOWNLOADED` também expira. O arquivo é apagado pelo mesmo job de limpeza (seção 12.1) — sem isso, todo export já baixado ficaria em disco para sempre.

### 6.1 Instrumentação do SLA de geração

O SLA de "minutos" (seção 7) só existe se for medido:

- **Timeout duro em `PROCESSING`:** batch que passa de 30 minutos em `PROCESSING` é marcado `FAILED` com `reason` de timeout pelo mesmo job diário. Sem isso, um job travado deixa o batch em `PROCESSING` para sempre e o cliente esperando sem erro nem resultado.
- **Alerta:** `ready_at - created_at > 15 minutos` gera alerta interno (mesmo canal do alerta de disco). É o gatilho que revela degradação antes de virar reclamação.
- **Métrica:** p50/p95 de `ready_at - created_at` exposto como métrica Micrometer, para o SLA ser acompanhável e não anedótico.

## 7. Fluxo — export self-service (único caminho)

```mermaid
sequenceDiagram
    participant C as Cliente
    participant UI as SYAX UI
    participant API as Export Service
    participant Q as Fila assíncrona
    participant D as Disco local (OCI)

    participant L as export_audit_log

    C->>UI: Solicita export (entidades + período)
    UI->>API: POST /exports (scope)
    API->>API: Dedupe por scope_hash - se existe batch READY válido, retorna ele
    API->>API: INSERT export_batch (status=REQUESTED, scope_hash)
    API->>L: action=REQUESTED (actor_id = requested_by)
    API-->>UI: batch_id
    API->>Q: Enfileira job de extração
    Q->>Q: Extrai dado por entidade, gera XLSX/CSV
    Q->>D: Grava arquivos em /var/syax/exports/{tenant_id}/{batch_id}/
    Q->>API: UPDATE export_batch (status=READY, file_paths, total_bytes, download_token, expires_at)
    Q->>L: action=GENERATED
    Q->>C: E-mail "seu export está pronto" (com link, não só notificação na UI)
    UI->>API: GET /exports/{batch_id}/status
    API-->>UI: READY (o token vai no link, não no polling)
    C->>UI: Baixa via GET /exports/download/{token}
    API->>API: Valida sessão do tenant + token, faz streaming do arquivo do disco
    API->>L: action=DOWNLOADED (ou DOWNLOAD_DENIED se token inválido/de outro tenant)
    API->>API: UPDATE status=DOWNLOADED, downloaded_at
    Note over Q,L: Job diário: 24h antes de expires_at envia e-mail de aviso;<br/>ao expirar, apaga arquivos e grava action=EXPIRED
```

**SLA técnico:** geração deve ser medida em minutos, não dias — não existe justificativa operacional para export de dado bruto levar mais que isso, dado que não há validação de conteúdo envolvida (diferente do import). Como isso é medido e o que acontece quando estoura: seção 6.1.

**Notificação por e-mail, não só polling na UI:** o cliente é avisado por e-mail (a) quando o export fica pronto e (b) 24h antes de expirar. Depender de o cliente ficar com a aba aberta esperando é justamente o cenário em que o arquivo expira sem ninguém baixar — e o caso mais comum de export (cancelamento) é o caso em que o cliente **menos** tende a voltar na UI.

As quatro `action` declaradas em `export_audit_log` são todas escritas pelo fluxo: `REQUESTED` no POST, `GENERATED` ao fim da extração, `DOWNLOADED`/`DOWNLOAD_DENIED` no endpoint de download e `EXPIRED` no job de limpeza.

## 8. Formato do arquivo exportado

Mesmo schema canônico usado no template de import (`migracao-dados-syax.md`, seção 4) — isso é o que garante a portabilidade real: o dado exportado do SYAX é reimportável em outro SYAX (outro tenant, ambiente de homologação) ou serve de referência de mapeamento para o cliente montar o import em outro ERP concorrente. Formato divergente entre import e export seria, na prática, uma forma sutil de dificultar a saída.

```json
{
  "entity_type": "CUSTOMER",
  "schema_version": "1.0",
  "exported_at": "2026-08-05T14:30:00Z",
  "tenant_id": "b3f1...",
  "row_count": 342,
  "fields": ["id", "razao_social", "cnpj", "endereco", "created_at", "updated_at"]
}
```

**Onde esse metadata vive (formato fechado, uma opção só):**

| Formato do export | Onde fica o metadata |
|---|---|
| XLSX | aba separada chamada `_syax_meta` — nunca misturada com as linhas de dado |
| CSV | arquivo irmão `{entity}.meta.json` no mesmo diretório — **nunca** embutido no corpo do CSV |

A regra é fechada porque a alternativa (bloco JSON no topo do arquivo) quebra o parser da Trilha 1 do import: um CSV com header de metadata antes do cabeçalho real não é mais um CSV válido para nenhum parser padrão, e o próprio SYAX não conseguiria reimportar o que exportou. Do lado do import, o parser **ignora/pula** esse metadata — a aba `_syax_meta` não é lida como dado, e o `.meta.json` é opcional (ver `migracao-dados-syax.md`, seção 6).

O array `fields` do exemplo acima não é digitado à mão em produção — é gerado a partir de `canonical_schema_field` (`migracao-dados-syax.md`, seção 4.3), a mesma tabela que a Trilha 2 do import usa para listar campos-alvo na tela de mapeamento. É isso que garante que os nomes de campo do export e os nomes esperados pelo import nunca divirjam por schema hardcoded em dois lugares.

### 8.1 Limitação conhecida: `GL_ENTRY` exporta mas não importa

`GL_ENTRY` (lançamentos/transações) está no escopo de export, mas **não** faz parte do vocabulário de `entity_type` do pipeline de import — que no MVP cobre só `CHART_OF_ACCOUNTS`, `CUSTOMER`, `PRODUCT` e `OPENING_BALANCE`. Na prática: o cliente consegue levar o histórico de lançamentos embora (que é o que a LGPD e a promessa de portabilidade exigem), mas não consegue reimportá-lo no SYAX. Isso é limitação declarada de v1, não bug — importar lançamento histórico exige regra de partida contábil que está fora do escopo do onboarding. Está registrado como item de v2 em `migracao-dados-syax.md`, seção 15.

## 9. O que fica fora, e como comunicar isso

| Categoria | Exporta? | Justificativa |
|---|---|---|
| Cadastros (Clientes, Produtos, Plano de Contas) | Sim, sempre | Dado bruto do cliente |
| Lançamentos/transações | Sim, sempre | Dado bruto do cliente |
| Saldos e histórico de auditoria (dado cru) | Sim, sempre | Dado bruto do cliente |
| Dashboards e relatórios consolidados prontos | Não | Produto — recriável a partir do dado bruto exportado |
| Regras de automação/workflow configuradas | Não | Configuração proprietária do SYAX, não dado |
| Integrações ativas (SEFAZ, Asaas, conciliação) | Não aplicável | Não é "dado" — é serviço vivo, encerra com o cancelamento |

Essa tabela deve estar documentada em local acessível ao cliente (central de ajuda, contrato), não descoberta na hora do cancelamento — comunicar isso com antecedência é o que separa de fato uma política de retenção honesta de uma armadilha.

## 10. Touchpoint de cancelamento

```mermaid
flowchart TD
    A[Cliente solicita export com reason=CANCELLATION] --> B[Export gerado normalmente - sem fricção técnica]
    B --> C[Trigger paralelo: notifica CS/sucesso do cliente]
    C --> D[Contato humano - entender motivo real]
    D --> E{Motivo é resolvível?}
    E -->|Sim - ex: preço, feature faltando| F[Oferta de retenção genuína]
    E -->|Não - ex: fechou empresa, trocou de stack| G[Cancelamento sem fricção adicional]
```

### 10.1 Tenant desativado antes do download

Cenário concreto e nada raro: o cliente pede o export com `reason=CANCELLATION`, o contrato encerra, o tenant é desativado — e só então ele tenta baixar. Com a regra da seção 5.3 (sessão autenticada obrigatória), ele não consegue logar e o export vira letra morta. Isso configuraria exatamente a retenção abusiva que a seção 2 rejeita.

**Regra:** quando o batch tem `reason='CANCELLATION'` ou o tenant entra em processo de encerramento, o link de download é enviado **por e-mail ao `requested_by`** e passa a valer como **token de posse puro** — o endpoint aceita o token sem sessão ativa. As três salvaguardas que tornam isso aceitável:

1. o token continua sendo os 32 bytes de `SecureRandom` da seção 5.3;
2. o e-mail vai para o endereço que já estava cadastrado **antes** do pedido de cancelamento, nunca para um informado no momento do pedido;
3. todo acesso por esse caminho grava `export_audit_log` com `action='DOWNLOADED'` e o IP de origem.

Esse é o único endpoint público do serviço, e a mecânica dele no gateway (entrada em `PUBLIC_PREFIXES`, tenant resolvido pelo batch e não por `SecurityUtils`) está na seção 5.5.

O prazo de 7 dias e o e-mail de aviso 24h antes de expirar (seção 7) valem igual — e são especialmente importantes aqui, porque é o cliente que menos volta na UI.

O touchpoint humano roda em paralelo ao export, nunca como bloqueio dele. Condicionar a entrega do dado a uma conversa de retenção é exatamente o tipo de prática que gera reclamação e desgasta a marca — a conversa acontece porque é boa prática de CS, não porque o cliente precisa "passar por ela" para conseguir os dados.

## 11. Métrica interna de saúde

Acompanhar `reason=CANCELLATION` em `export_batch` ao longo do tempo como proxy de churn precoce — mas sem usar isso para atrasar ou complicar o export em si. É sinal para o time de produto/CS agir, não gatilho para fricção técnica.

## 12. Infraestrutura — disco local vs. object storage

### 12.0 Diretório de trabalho: uma property, dois ambientes

Todo caminho de arquivo deste pipeline sai de uma única property; **nenhum path é literal no código Java**, e não existe ramo condicional por sistema operacional em lugar nenhum.

```yaml
# migracao-service/src/main/resources/application.yml
syax:
  export:
    base-dir: ${SYAX_EXPORT_DIR:${java.io.tmpdir}/syax-exports}
    retention-days: ${SYAX_EXPORT_RETENTION_DAYS:7}
```

| Ambiente | `SYAX_EXPORT_DIR` | Efeito |
|---|---|---|
| Desenvolvimento (Windows ou Linux) | não definida | cai no default: temp dir da máquina |
| Teste automatizado | não definida | sobrescrita por `@TempDir` do JUnit (ver 12.2) |
| OCI | `/var/syax/exports` | volume Docker nomeado (ver 12.1) |

O serviço monta os caminhos com `Path.of(baseDir, tenantId, batchId)` — `Path` já resolve o separador do sistema, então o mesmo código grava em `C:\Users\...\Temp\syax-exports\...` na máquina do desenvolvedor e em `/var/syax/exports/...` no container. Usar `"/var/syax/exports/" + tenantId` como string concatenada é o que quebraria a paridade, e é justamente o que a property elimina.

Vale notar que `file_paths` guarda caminho absoluto do ambiente que gerou o batch. Isso é aceitável porque o arquivo é transiente (7 dias) e regenerável — mas significa que um dump de banco restaurado de produção em desenvolvimento traz paths que não existem ali. O download nesse caso falha com "arquivo não encontrado", não com stacktrace: o endpoint checa `Files.exists()` antes de abrir o stream e trata a ausência como batch expirado.

### 12.1 Decisão para o MVP: disco local na instância OCI

Numa instância Compute OCI single-node (ex: `VM.Standard.A1.Flex`, Ampere ARM64 — camada Always Free cobre até 4 OCPU/24GB RAM/200GB block storage; shape paga equivalente se o Always Free não bastar), armazenar os arquivos de export no próprio filesystem elimina a dependência de object storage sem perder funcionalidade — bucket só se justifica quando a aplicação escala para múltiplas instâncias sem disco compartilhado, o que não é o cenário do MVP.

**O serviço roda em container**, no mesmo pipeline Docker/Jenkins dos outros sete serviços do monorepo (CLAUDE.md) — não há systemd, `useradd` de host nem nginx próprio nesta topologia: TLS e roteamento são do `gateway` (porta 8090), e o processo é supervisionado pelo Docker (`restart: unless-stopped`), não por unit file. O `Dockerfile` segue exatamente o dos demais (multi-stage `eclipse-temurin:25`, usuário não-root `spring`), com uma linha a mais para o diretório de exports:

```dockerfile
# ... mesmo multi-stage dos demais serviços, usuário spring:spring
RUN mkdir -p /var/syax/exports && chown spring:spring /var/syax/exports
USER spring:spring
EXPOSE 8094
```

**Persistência via volume Docker nomeado**, não bind mount de diretório do host:

```yaml
migracao-service:
  image: vitorff1234/migracao-service:latest
  environment:
    SYAX_EXPORT_DIR: /var/syax/exports
  volumes:
    - syax_exports:/var/syax/exports
```

A escolha por volume nomeado não é estética. Num bind mount, o diretório do host pertence ao UID que o criou, enquanto o processo dentro do container é o usuário `spring` (UID de sistema atribuído pelo `adduser -S` do Alpine) — a primeira escrita falha com `AccessDeniedException` até alguém acertar o `chown` com o UID certo, que ninguém lembra qual é. Um volume nomeado herda dono e permissão do diretório que já existe na imagem no primeiro mount, então o `chown spring:spring` do `Dockerfile` resolve o problema de uma vez, e continua valendo em toda máquina que subir a imagem.

**Sem o volume, o export desaparece no deploy seguinte** — o filesystem do container é efêmero, e o pipeline publica `:latest` a cada build. Esse é o modo de falha mais provável de toda esta seção: um batch em `READY`, com `download_token` válido no banco, apontando para um arquivo que o `docker run` anterior levou junto. O cliente vê "arquivo não encontrado" no que deveria ser o caminho feliz.

O staging de import (`/var/syax/imports`) é um volume separado, com TTL próprio de 30 dias e job de purga do outro lado do pipeline — ver `migracao-dados-syax.md`, seção 12. Guarda dado pessoal de terceiros e não é coberto pelo job de limpeza de export.

Porta HTTP: `8094`, seguindo a numeração dos demais serviços do CLAUDE.md (`fiscal-service` usa 8093). Exposição externa é só pelo gateway (seção 5.5) — a porta do container não precisa estar aberta na Security List da VCN, apenas alcançável na rede interna do Docker. A regra de Security List/NSG vale para as portas do gateway; esquecê-la é a causa mais comum de "serviço no ar mas ninguém acessa de fora" em Compute OCI.

**Limpeza de arquivos expirados** — job Spring, mantém a lógica junto do código em vez de espalhada em cron externo. Filtra por `expires_at` com status em `{READY, DOWNLOADED, FAILED}`: batch baixado também precisa ser limpo (senão o arquivo fica em disco para sempre), e batch que falhou pode ter deixado arquivos parciais.

```java
private static final Set<ExportStatus> LIMPAVEIS = EnumSet.of(READY, DOWNLOADED, FAILED);

// ponytail: sem lock distribuído — instância única no MVP. Se o serviço escalar
// (mesmo gatilho que move o storage para o bucket, 12.3), envolver com o
// DistributedLockService do billing-service, senão N instâncias apagam em paralelo.
@Scheduled(cron = "0 0 3 * * *") // 3h da manhã, todo dia
public void cleanupExpiredExports() {
    List<ExportBatch> expired = exportBatchRepo
            .findByExpiresAtBeforeAndStatusIn(Instant.now(), LIMPAVEIS);
    for (ExportBatch batch : expired) {
        try {
            // FAILED pode nem ter chegado a gravar file_paths
            if (batch.filePaths() != null) {
                for (String path : batch.filePaths().values()) {
                    Files.deleteIfExists(Path.of(path));
                }
                // remove o diretório {batch_id}/ vazio; sem isso ele acumula para sempre
                Files.deleteIfExists(batch.batchDir());
            }
            batch.setStatus(EXPIRED);
            exportBatchRepo.save(batch);
            auditLog.record(batch, EXPIRED);
        } catch (IOException e) {
            // uma falha de I/O não pode abortar a varredura dos outros batches
            log.warn("Falha ao limpar export {}: {}", batch.id(), e.getMessage());
        }
    }
}
```

O mesmo job faz a varredura de timeout da seção 6.1 (`PROCESSING` há mais de 30min → `FAILED`) e a checagem de deadline da fila concierge do import (`migracao-dados-syax.md`, seção 8).

**Monitoramento de disco** — diferente de bucket, aqui disco cheio derruba a aplicação inteira, não só o export. Isso **não** precisa de cron nem de webhook próprio: o `diskSpace` health indicator do Actuator já vem pronto, o Prometheus já raspa `/actuator/prometheus` de cada serviço e o Grafana já está de pé (CLAUDE.md, Observabilidade). Basta apontar o indicador para o diretório de exports e criar a regra de alerta no stack que existe:

```yaml
management:
  health:
    diskspace:
      path: ${syax.export.base-dir}
      threshold: 2GB        # health DOWN abaixo disso
```

O alerta de "disco acima de 85%" vira uma regra Prometheus sobre `disk_free_bytes`, no mesmo canal dos alertas de SLA de geração (seção 6.1) e do `job_segundos_desde_ok` do billing. Um cron com `curl` para webhook seria um segundo caminho de alerta para manter, monitorando o mesmo número que o Actuator já publica.

**Backup** — os arquivos de export são transientes e regeneráveis a partir do banco a qualquer momento, então não precisam de backup próprio. O que precisa é o Postgres:

```bash
# /usr/local/bin/pg-backup.sh
#!/bin/bash
set -euo pipefail          # sem pipefail, pg_dump falhando + gzip OK = "sucesso" com dump vazio
DEST=/var/backups/syax
# Postgres roda em container (compose.yaml): dump por docker exec, não pg_dump no host.
docker exec -i postgres pg_dump -U "$DB_USER" loop-erp | gzip > "$DEST/syax_$(date +%F).sql.gz"
find "$DEST" -name 'syax_*.sql.gz' -mtime +30 -delete   # rotação: mantém 30 dias
```

```bash
# /etc/cron.d/pg-backup
0 2 * * * root /usr/local/bin/pg-backup.sh   # precisa de acesso ao socket do Docker
```

Os dois detalhes não são preciosismo: sem `pipefail`, o exit code do pipe é o do `gzip`, então um `pg_dump` que morre no meio produz um `.gz` truncado marcado como sucesso — o backup só se revela inútil no dia do restore. E sem rotação, o diretório de backup cresce até encher o disco, que na instância single-node derruba a aplicação inteira (o mesmo risco da seção de monitoramento acima).

Mandar essa cópia para fora da instância (ex: `rclone`/`restic` para o OCI Object Storage — a camada Always Free já inclui 10GB, suficiente pra esse uso — ou outro storage barato só de disaster recovery) é o único ponto onde vale ter algo "fora da instância" — não é infra de produto, é seguro contra perda total da máquina.

### 12.2 Como isso se testa localmente

O pipeline inteiro é testável sem OCI, sem bucket e sem tocar em disco real — o que mantém a regra do projeto de que teste não depende de `curl` nem de infra externa:

- **Geração e limpeza:** `@TempDir` do JUnit 5 sobrescrevendo `syax.export.base-dir` via `@DynamicPropertySource`. O job da seção 12.1 é verificável criando dois batches (um expirado, um vigente) e afirmando que só o primeiro sumiu do diretório e virou `EXPIRED` — o teto de `attempt_count`, o timeout de 30min em `PROCESSING` e o `total_bytes` entram no mesmo teste de serviço.
- **Endpoints:** `@WebMvcTest` + `MockMvc`, como no `auth-service`. O caso que mais importa cobrir é o da seção 5.3: token válido apresentado com sessão de **outro** tenant tem que devolver 404 (nunca 403) e gravar `DOWNLOAD_DENIED`.
- **Dedupe:** `scope_hash` é função pura do `scope` normalizado — teste unitário direto, sem Spring.
- **Infra local:** Postgres e Kafka já sobem pelo `compose.yaml` do repositório; este serviço não acrescenta nenhuma dependência de infra nova. Redis só entraria junto com o lock distribuído, que o MVP não usa.

O que **não** dá para validar localmente, e portanto só se confirma no primeiro deploy: a permissão de escrita no volume nomeado e a sobrevivência dos arquivos a um redeploy. Os dois se verificam em um minuto na instância — gerar um export, rodar `docker compose up -d --force-recreate migracao-service`, baixar o mesmo token.

### 12.3 Alternativa: OCI Object Storage standalone

Object Storage pode ser contratado isoladamente dentro do mesmo tenancy OCI — não exige mudar a topologia dos demais serviços. Vale considerar se, no futuro, a aplicação escalar para múltiplas instâncias sem disco compartilhado, ou se quiser tirar do código a responsabilidade de lifecycle/backup.

- **Custo:** ~$0,0255/GB/mês de storage (tier Standard) + egress — a OCI libera **10 TB/mês de saída de dados gratuitos**, bem acima do volume esperado de export de ERP (arquivos pequenos por tenant), o que na prática zera o custo de egress que pesa em alternativas como S3; storage fica na casa de centavos/mês no volume do MVP.
- **Lifecycle policy do bucket** (Object Lifecycle Management, mesmo conceito do S3) substitui o `@Scheduled` de limpeza:
  ```json
  { "rules": [{ "name": "expire-exports", "isEnabled": true, "action": "DELETE", "timeAmount": 7, "timeUnit": "DAYS" }] }
  ```
- **IAM restrito** — política OCI IAM (ex.: `allow group ExportService to manage objects in compartment syax where target.bucket.name='syax-exports'`) limitada ao bucket específico, nunca ao tenancy inteiro.
- **Consumo por tenant continua vindo de `total_bytes`** (seção 5.4), nunca de `ListObjects` por prefixo: o serviço grava o tamanho no momento do upload, exatamente como faz no disco local. A migração troca o destino do arquivo, não a fonte da métrica.
- **Pre-Authenticated Request (PAR)** — equivalente OCI à presigned URL da S3 — tira a carga de download da própria instância: o cliente baixa direto do Object Storage, não pela aplicação Spring Boot.

Para o estágio atual (MVP, onboarding em andamento), disco local é a escolha mais simples — uma dependência a menos para gerenciar, com espaço de sobra no block storage da instância contratada. Migrar para OCI Object Storage é decisão a revisitar quando a arquitetura mudar (múltiplas instâncias) ou o volume justificar, não uma otimização prematura agora.
