# Cenários manuais do migracao-service

Tudo aqui é **não testado**. Cenário 1 = item 1 da revisão (upload de ~5 MB pelo gateway).

## O que subir (nesta ordem)
1. `docker compose up -d postgres zookeeper kafka redis`
2. `./mvnw spring-boot:run -pl liquibase-service` (aplica o schema `migracao` e os changesets 001–007; depois ele encerra)
3. `registry` (8761), depois `auth-service` (8085), `migracao-service` (8094) e por último o `gateway` (8090).
   O gateway roteia `/migracao/**` para `lb://migracao-service` via Eureka, então o migracao-service precisa estar registrado.
   Exemplo (um terminal por serviço): `JAVA_TOOL_OPTIONS="-Xmx256m -Xss512k" SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run -pl <modulo>`
4. Variáveis: `DB_USER`, `DB_PASS`, `JWT_SECRET` (o MESMO no auth-service e no gateway, mín. 32 caracteres), `KAFKA_BROKERS`.
   `partner-service`, `billing-service` e `cadastro-service` **não** são necessários para este cenário
   (cadastro-service só entra quando você for promover o import, passo posterior).
5. Precisa de um tenant com owner logável (CNPJ, e-mail, senha) e a permissão `MIGRACAO_IMPORTAR`
   (o owner a recebe pelo changeset `migracao-007-grant-migracao-proprietario` ou pelo bootstrap; se foi criado antes, relogue).

## Cenário 1 — upload de ~5 MB pelo gateway
1. Gere o arquivo: `powershell -File testes-manuais\migracao\gerar-csv-5mb.ps1` → `clientes-5mb.csv` (~5 MB, 30.000 linhas, CPFs válidos).
2. Postman: importe `migracao.postman_collection.json` e `migracao.local.postman_environment.json`; preencha `cnpj`, `email`, `password` no environment e selecione o environment.
3. Rode `00 Login` (guarda `token`), depois `01 Upload` (no campo `arquivo`, selecione o `clientes-5mb.csv`).
4. **Esperado:** `202 Accepted` com `id` do lote. **Falha = 413 ou 500** (multipart barrado ou estourado no gateway).
5. Rode `02 Status` algumas vezes: `UPLOADED/VALIDATING` → `READY` (ou `AWAITING_FIX` se houver erro; ver `03 Erros`).
6. Confira no disco: `<SYAX_IMPORT_DIR>/<tenantId>/<batchId>/original.csv` com ~5 MB (tamanho igual ao enviado).
7. Controle: repita com `-Linhas 100` (arquivo pequeno) para separar "upload quebrou" de "tamanho quebrou".

### Se der erro, me mande
Status e corpo da resposta, o log do `gateway` e do `migracao-service` no horário (procure pelo `correlationId`).
