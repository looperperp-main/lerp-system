# Roteiro de teste da branch `fix-revisao-auditoria-billing`

> Última atualização: 2 de janeiro de 2027

Cobre tudo o que a branch tem além da `main`. Nada foi rodado por quem escreveu. Marque cada item ao conferir.

## 0. Preparação

- [ ] **Antes de migrar**, procurar perfis com nome iniciado em `ROLE_` ou igual a um código de permissão (achado 10.0):
  `SELECT tenant_id, name FROM auth.role WHERE name LIKE 'ROLE\_%' OR name IN (SELECT code FROM auth.permission);`
- [ ] Definir `REDIS_PASSWORD` também no ambiente local (o `billing-service` não sobe sem ela).
- [ ] `JWT_SECRET` com 32 caracteres ou mais no gateway e no `auth-service`.
- [ ] Rodar o `liquibase-service` **antes** dos serviços: aplica `auth-schema-025` e `emissao-schema-014`.
- [ ] Sair e entrar de novo em todos os portais: o token antigo não tem as permissões novas.
- Login tem limite de 5 tentativas por IP a cada 10 minutos. Um 429 durante o teste é isso.

Usuários necessários: **APP_OWNER**; **proprietário** de um tenant; **usuário comum** desse tenant, com um perfil sem permissões; um **segundo tenant**.

## 1. Testes automatizados

```
./mvnw verify -pl auth-service,billing-service,partner-service,cadastro-service,operacoes-service,emissao-fiscal-service,fiscal-service,gateway -am
```

Sem Docker, acrescentar `"-DskipITs"`. Nos fronts: `npm test` em `Angular/erp-front-end-admin` e em `Angular/erp-front-end-web`.

## 2. Banco (depois do Liquibase)

- [ ] Existe a tabela `emissao.parametro_plataforma`, vazia.
- [ ] Criadas `PARCEIRO_MANAGE` (PLATFORM), `EMISSAO_CONFIGURAR`, `EMISSAO_EMITIR` e `MINHA_ASSINATURA_GERENCIAR` (TENANT).
- [ ] As permissões de domínio `TENANT` passaram a `PLATFORM`.
- [ ] O perfil `PROPRIETARIO` tem todas as permissões `TENANT` e nenhuma `PLATFORM` (exceção: o tenant do admin da plataforma).

## 3. Segurança e permissões

| # | Passo | Esperado |
|---|---|---|
| 3.1 | Proprietário cria o perfil `ROLE_APP_OWNER`, atribui a si e loga em `/auth/login` | Não vira admin da plataforma; rotas de admin dão 403 |
| 3.2 | Usuário de tenant: `GET /partner/api/v1/partners`, `PUT .../{id}`, `PATCH .../{id}/approve` | 403 |
| 3.3 | APP_OWNER nas mesmas rotas, pela tela de parceiros | Funciona |
| 3.4 | Parceiro logado abre os próprios dados; visitante envia o pedido público de parceria | Funciona |
| 3.5 | Usuário logado: `/partner/actuator/loggers` e `/billing/actuator/loggers` pelo gateway, GET e `POST .../ROOT` | Negado |
| 3.6 | Painel de diagnóstico: ler e trocar nível de log de billing, partner, cadastro, operações e emissão | Continua funcionando |
| 3.7 | Usuário comum cria, altera, exclui e muda status de produto, cliente, fornecedor e tabela de preço | 403; a leitura segue aberta |
| 3.8 | Dar ao perfil só a permissão de inclusão de produto | Inclui, mas não altera |
| 3.9 | Proprietário faz o CRUD completo de todos os cadastros | Funciona em todas as telas |
| 3.10 | Usuário comum envia certificado, credencia, emite e cancela nota | 403; a consulta segue aberta |
| 3.11 | Dar `EMISSAO_EMITIR` sem `EMISSAO_CONFIGURAR` | Emite e cancela, não troca certificado |
| 3.12 | Usuário comum abre o checkout e cancela a assinatura | 403; o proprietário consegue |
| 3.13 | Portal do tenant: usuário com permissão de atribuir perfil dá a alguém um perfil com permissão que ele não tem | 403; perfis que o alvo já tinha continuam passando ao salvar a lista |
| 3.14 | Quem tem `USER_UPDATE` tenta definir a senha do proprietário | 403; o próprio proprietário consegue |
| 3.15 | Usar o token do link de convite como `Authorization: Bearer` em qualquer API | 401 |
| 3.16 | Login de admin, tenant e parceiro, e renovação do token | Seguem funcionando |
| 3.17 | Aceitar um convite pelo link | Segue funcionando |
| 3.18 | Subir o gateway com `JWT_SECRET` curto | Não sobe |
| 3.19 | Follow-up de parceiro com mensagem `<a href="x">teste</a>` e nome com `<b>` | E-mail mostra o texto literal, sem link nem negrito |
| 3.20 | Prometheus (`:9090/targets`) com o gateway no ar | Target do gateway `UP` (antes: 401) |
| 3.21 | Em produção, reiniciar o nginx (`docker compose -f compose.prod.yaml restart nginx`) **antes** de subir o gateway novo; depois `GET https://DOMINIO/gw/actuator/prometheus`, sem token e logado | 404 do nginx nos dois casos |
| 3.22 | `GET :8090/actuator/metrics` sem token | 401 |
| 3.24 | Subir o gateway com `SPRING_PROFILES_ACTIVE=prod` e chamar rotas de `billing`, `partner` e `operacoes` | Chegam ao serviço (antes: o profile `prod` deixava só `auth` e `cadastro`, em `localhost`) |
| 3.23 | Portal de parceiros: trocar o valor de `partner_token` no `localStorage` e abrir Clientes (`npm test` em `Angular/erp-front-end-partner`) | Volta ao login |

## 4. Minha Conta (portal web, `/web/minha-conta`)

- [ ] O menu leva à tela.
- [ ] Senha atual errada: mensagem de erro, sem deslogar.
- [ ] Errar várias vezes: conta bloqueada, como no login.
- [ ] Nova senha com menos de 14 caracteres, confirmação diferente ou igual à atual: recusada.
- [ ] Troca válida: volta ao login; a senha antiga não entra; a sessão aberta em outro navegador não renova o token.
- [ ] Logins recentes mostram só os do próprio usuário, com sucesso e falha.

## 5. Portal admin

### 5.1 Auditoria
- [ ] Filtrar por usuário, ação, tipo de alvo e período, sozinhos e combinados.
- [ ] Data inicial maior que a final: aviso, sem consulta.
- [ ] Registros do próprio dia final aparecem.
- [ ] Trocar de página mantém o filtro; filtrar volta à primeira página; "Limpar" traz tudo.
- [ ] Ordem: mais recente primeiro.

### 5.2 Permissões do perfil
- [ ] Permissões agrupadas por domínio, com busca; lista completa mesmo com mais de 100.
- [ ] Marcar e desmarcar um grupo inteiro.
- [ ] Salvar inclusões e remoções juntas e reabrir: estado correto.
- [ ] Fechar sem salvar: nada muda.

### 5.3 Parâmetros de Emissão (`/admin/emissao/parametros`)
- [ ] APP_OWNER vê a tela, com os padrões do servidor como sugestão nos campos; outro usuário recebe 403.
- [ ] Versão `1.2` ou `abc`: recusada. `1.02`: aceita.
- [ ] URL `http://...`, `https://exemplo.com` ou `https://nfse.gov.br.exemplo.com`: recusada.
- [ ] Ambiente Produção: o botão Salvar só aparece com a confirmação marcada.
- [ ] Limpar um campo e salvar: volta ao padrão do servidor.
- [ ] Salvar gera `UPDATE_PARAMETRO_EMISSAO` na auditoria.
- [ ] Sem nada gravado, a emissão usa a variável de ambiente, como antes.
- [ ] Gravar outra versão de leiaute e emitir NFS-e: o XML da DPS sai com ela, sem redeploy.
- [ ] O ambiente gravado vale para NF-e e NFS-e emitidas pelo pedido (testar **só com Homologação**).
- [ ] O export de dados do tenant não inclui `parametro_plataforma`.

## 6. Pedido de venda (`operacoes-service`)

### 6.1 Validação de cadastros

| # | Passo | Esperado |
|---|---|---|
| 6.1.1 | Criar pedido com cliente, produto, vendedor, condição, transportadora e depósito ativos | Cria |
| 6.1.2 | Cliente inativo | 400 "Cliente inativo" |
| 6.1.3 | Vendedor, condição, transportadora ou depósito inativo | 400 "…: cadastro inexistente ou inativo", citando o campo |
| 6.1.4 | ID de outro tenant em qualquer referência | 400, como inexistente |
| 6.1.5 | Item de serviço sem código de serviço no cadastro | 400 citando o nome do serviço |
| 6.1.6 | Inativar o cliente ou a condição depois de criar; confirmar o pedido | 400 |
| 6.1.7 | Inativar transportadora ou depósito; expedir | 400 |
| 6.1.8 | Editar pedido em rascunho sem mexer na transportadora | Salva |

### 6.2 DIFAL (venda para outra UF)

A UF de destino precisa de alíquota interna em `matriz_tributaria`.

| # | Cliente e emitente | Esperado |
|---|---|---|
| 6.2.1 | Indicador de IE 9, emitente fora do Simples | Snapshot com DIFAL |
| 6.2.2 | Indicador 1 (contribuinte) | Sem DIFAL |
| 6.2.3 | Indicador 9, emitente no Simples Nacional | Sem DIFAL |
| 6.2.4 | Indicador 9, venda dentro da UF | Sem DIFAL |
| 6.2.5 | Cliente **sem** indicador preenchido | Tratado como não contribuinte |
| 6.2.6 | UF sem alíquota interna | 400 com mensagem compreensível |
| 6.2.7 | Cliente sem endereço | Calcula como antes, sem erro novo |

A emissão da NF-e interestadual a não contribuinte continua recusada (o grupo de DIFAL não é montado). Falta confirmar com o contador a dispensa no Simples.

## 7. Produto e billing

- [ ] Produto do tipo serviço: cClassTrib vira lista (`GET /fiscal/cclasstrib`); mercadoria segue com texto livre.
- [ ] Serviço com código antigo fora da lista: o campo mostra o valor, não fica em branco.
- [ ] `fiscal-service` desligado: o cadastro cai no campo de texto.
- [ ] `billing-service` sobe sem o cache de status e sem o `annualGuard`.
- [ ] Webhook de pagamento ativa a assinatura e gera a comissão; dunning suspende e cancela como antes.
- [ ] Checkout com Pix no sandbox do Asaas (o achado 2.7 foi fechado só pela documentação).

## Fora deste roteiro

- Achado 10.10 (`/api/v1/interno/**` alcançável pelo gateway) e 7.7 (trial por rotação de CNPJ) continuam abertos.
- `application-prod.properties` do gateway declara só duas rotas, ambas em `localhost`: conferir antes de publicar.
- A troca da exceção em `TokenService` não muda comportamento; o item 3.16 cobre.
