# Rotação do `JWT_SECRET`

> Última atualização: 2 de janeiro de 2027

## Quando trocar

- Na hora, se o valor vazou ou pode ter vazado (`.env` copiado, log, máquina comprometida).
- Quando alguém com acesso ao `.env` de produção deixar a sociedade ou o projeto.
- Fora isso, a cada 12 meses.

## O que a troca derruba

A chave é única (HS256) e não há período com duas chaves: o valor antigo deixa de valer na hora.

| Item | Efeito |
|---|---|
| Access token (1 h por padrão) | 401. A pessoa precisa entrar de novo. |
| Link de convite (7 dias) | Para de funcionar. O parceiro reenvia os convites que ainda estão em `CONVIDADO`. |
| Refresh token | Continua válido: é um valor aleatório guardado no banco, não é assinado. |
| Link de "esqueci minha senha" | Continua válido, pelo mesmo motivo. |

**Se a chave vazou**, trocar não basta: quem teve a chave pode ter forjado um token de
administrador. Revise a auditoria do período. Se o banco também foi exposto, revogue os refresh
tokens (`UPDATE auth.refresh_token SET revoked_at = now() WHERE revoked_at IS NULL;`).

## Como trocar (produção)

Fazer em horário de pouco uso.

1. Gerar o valor: `openssl rand -base64 48` (o mínimo aceito é 32 caracteres).
2. Trocar `JWT_SECRET` no `.env` do servidor. Gateway e `auth-service` leem o mesmo valor.
3. `docker compose -f compose.prod.yaml up -d` (recria os containers com a variável nova).
4. `docker compose -f compose.prod.yaml restart nginx` (o nginx guarda o IP antigo do gateway).
5. Conferir o login nos três portais e reenviar os convites pendentes.

## Se um dia a troca não puder derrubar sessão

Aceitar duas chaves na verificação (atual e anterior) no gateway e no `JwtFilter`, e assinar só
com a atual. Não vale a pena enquanto o token durar 1 hora.
