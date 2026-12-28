package com.l.erp.common.util;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public class Constants {

    private Constants(){
        //construtor vazio
    }

    public static final BigDecimal DEFAULT_COMMISSION_RATE = new BigDecimal("10.00");

    /** Ator usado em auditoria de ações do sistema (eventos Kafka, crons) — sem usuário logado. */
    public static final UUID SYSTEM_ACTOR_ID = new UUID(0L, 0L);

    public static final String EMAIL  = "email";
    public static final String ISSUER  = "L-ERP-auth-service";

    public static final String STATUS = "status";
    public static final String STATUS_PENDENTE  = "PENDENTE";
    public static final String STATUS_ATIVO     = "ATIVO";
    public static final String STATUS_REPROVADO = "REPROVADO";
    public static final String STATUS_INATIVO   = "INATIVO";

    public static final String SYSTEM = "SYSTEM";
    public static final String ADMIN = "ADMIN";
    public static final String ATIVO = "ATIVO";
    public static final String INACTIVE = "INACTIVE";
    public static final String BLOCKED = "BLOCKED";
    public static final String UNBLOCKED = "UNBLOCKED";

    public static final String UTF8 = "UTF-8";
    public static final String EQ_ERP = "Equipe Syax";

    public static final String SUCCESS = "SUCCESS";
    public static final String ERROR   = "ERROR";
    public static final String VALIDATION_ERROR   = "Erro de validação";
    public static final String FAILED  = "FAILED";

    public static final String TENANT = "TENANT";
    public static final String USER = "USER";
    public static final String ROLE = "ROLE";
    public static final String PERMISSION = "PERMISSION";
    public static final String USER_ROLE = "USER_ROLE";

    public static final String INSERT = "INSERT";
    public static final String ASSIGN = "ASSIGN";
    public static final String UPDATE = "UPDATE";
    public static final String CANCEL = "CANCEL";
    public static final String DELETE = "DELETE";
    public static final String TENANT_NOT_FOUND= "Tenant não Encontrado!";
    public static final String TENANT_CREATION = TENANT + "_" + INSERT;
    public static final String TENANT_UPDATE = TENANT + "_" + UPDATE;
    public static final String TENANT_CANCEL= "TENANT" + "_" + CANCEL;
    public static final String TENANT_ACTIVATE = TENANT + "_ACTIVATE";
    public static final String TENANT_ATIVACAO_APENAS_PENDENTE =
            "Só é possível ativar manualmente um tenant com status Pendente.";
    public static final String TENANT_SUBSCRIPTION_ACTIVATED = TENANT + "_SUBSCRIPTION_ACTIVATED";

    public static final String ASSINATURA = "ASSINATURA";
    public static final String ASSINATURA_REPROCESS = "ASSINATURA_REPROCESS";
    public static final String ASAAS_EVENT_PAYMENT_RECEIVED = "PAYMENT_RECEIVED";
    public static final String ASSINATURA_CANCEL_ADMIN = "ASSINATURA_CANCEL_ADMIN";
    public static final String ASSINATURA_NOT_FOUND = "Assinatura não encontrada";
    /** Status de cobrança do Asaas que contam como "pago" (webhook e reconciliação). */
    public static final java.util.Set<String> ASAAS_PAID_STATUSES = java.util.Set.of("RECEIVED", "CONFIRMED", "RECEIVED_IN_CASH");

    public static final String USER_CREATION = USER + "_" + INSERT;
    public static final String USER_UPDATE = USER + "_" + UPDATE;
    public static final String USER_UNLOCK = USER + "_UNLOCK";
    public static final String USER_NOT_FOUND= "Usuário não Encontrado";
    public static final String USER_NOT_LOCKED = "Usuário não está bloqueado";

    public static final String USER_HAS_OWNER_MARKER= "Usuário não pode ser cancelado/excluído pois possui um marker de proprietário";

    public static final String USER_EMAIL_NOT_CORRECT = "Credenciais Inválidas - Senha ou Email incorretos";
    public static final String USER_INACTIVE = "Usuário Inativo";

    public static final String PERMISSION_CREATION = PERMISSION + "_" + INSERT;
    public static final String PERMISSION_UPDATE = PERMISSION + "_" + UPDATE;
    public static final String PERMISSION_DELETE = PERMISSION + "_" + DELETE;
    public static final String PERMISSION_NOT_FOUND = "Permissão não encontrada";

    public static final String ROLE_CREATION = ROLE + "_" + INSERT;
    public static final String ROLE_UPDATE = ROLE + "_" + UPDATE;
    public static final String ROLE_DELETE = ROLE + "_" + DELETE;
    public static final String ROLE_NOT_FOUND = "Role não encontrada!";

    public static final String ROLE_PERMISSION = ROLE + "_" + PERMISSION;
    public static final String ROLE_PERMISSION_CREATION = ROLE_PERMISSION + "_" + INSERT;
    public static final String ROLE_PERMISSION_ASSIGNMENT = ROLE_PERMISSION + "_" + ASSIGN;
    public static final String ROLE_PERMISSION_UPDATE = ROLE_PERMISSION + "_" + UPDATE;
    public static final String ROLE_PERMISSION_DELETE = ROLE_PERMISSION + "_" + DELETE;

    public static final String USER_ROLE_CREATION = USER_ROLE + "_" + INSERT;
    public static final String USER_ROLE_UPDATE   = USER_ROLE + "_" + UPDATE;
    public static final String USER_ROLE_DELETE   = USER_ROLE + "_" + DELETE;


    public static final String USUARIO_NAO_AUTENTICADO= "Usuário não autenticado";
    public static final String USUARIO_UUID_NAO_ENCONTRADO= "Usuário logado não possuí UUID! Contate um administrador do sistema.";

    public static final int MAX_FAILED_ATTEMPTS = 5;
    public static final Duration LOCK_DURATION = Duration.ofMinutes(30);
    public static final String MAXIMUM_PAYMENT_VALUE_PERCENT = "100.00";
    public static final String _ID = " - id: ";

    // Eventos de Login/Auditoria
    public static final String LOGIN = "LOGIN";
    public static final String LOGOUT = "LOGOUT";
    public static final String LOGIN_SUCCESS = LOGIN + "_" + SUCCESS;
    public static final String LOGIN_FAILED = LOGIN + "_" + FAILED;
    public static final String LOGIN_LOCKED = LOGIN + "_LOCKED";
    public static final String LOGIN_USER_INACTIVE = LOGIN + "_USER_INACTIVE";
    public static final String USER_UNLOCKED = "USER_UNLOCKED";

    // Tenant Login
    public static final String TENANT_LOGIN = "TENANT_LOGIN";
    public static final String TENANT_LOGIN_SUCCESS = TENANT_LOGIN + "_" + SUCCESS;
    public static final String TENANT_LOGIN_FAILED = TENANT_LOGIN + "_" + FAILED;
    public static final String TENANT_NOT_ACTIVE = "Empresa inativa ou bloqueada. Entre em contato com o suporte.";
    public static final String TENANT_CNPJ_NOT_FOUND = "Empresa não encontrada. Verifique o CNPJ informado.";

    //GRUPO C
    public static final String GROUP_C = "GROUP_CLIENT";
    public static final String GROUP_C_NOT_FOUND = "Grupo de cliente não encontrado";
    public static final String GROUP_C_ALREADY_EXISTS = "Já existe um grupo de cliente com este nome";
    public static final String AUDIT_TOPIC = "audit.events";
    public static final String GROUP_C_CREATION = GROUP_C + "_" + INSERT;
    public static final String GROUP_C_UPDATE = GROUP_C + "_" + UPDATE;

    public static final String TENANT_ASSOC_ERROR = TENANT + "_" + ERROR + "_ Voce nao está autorizado a realizar essa operacao";

    public static final String DEPOSITO = "DEPOSITO";
    public static final String DEPOSITO_CREATION = DEPOSITO + "_" + INSERT;
    public static final String DEPOSITO_UPDATE = DEPOSITO +"_" + UPDATE;
    public static final String DEPOSITO_NOT_FOUND = "Deposito nao encontrado!";
    public static final String DEPOSITO_ALREADY_EXISTS = "Já existe um deposito com este nome";

    public static final String COND_PAG = "CONDICAO_PAGAMENTO";
    public static final String COND_PAG_CREATION = COND_PAG + "_" + INSERT;
    public static final String COND_PAG_UPDATE = COND_PAG +"_" + UPDATE;
    public static final String COND_PAG_NOT_FOUND = "Condição de Pagamento nao encontrada!";
    public static final String COND_PAG_ALREADY_EXISTS = "Já existe uma Condição de Pagamento com este nome";

    public static final String COND_PAG_PAR = "CONDICAO_PAGAMENTO_PARCELA";
    public static final String COND_PAG_PAR_CREATION = COND_PAG_PAR + "_" + INSERT;
    public static final String COND_PAG_PAR_UPDATE = COND_PAG_PAR +"_" + UPDATE;

    public static final String PESSOA = "PESSOA";
    public static final String PESSOA_CREATION = PESSOA + "_" + INSERT;
    public static final String PESSOA_UPDATE = PESSOA +"_" + UPDATE;
    public static final String PESSOA_DELETE = PESSOA +"_" + DELETE;
    public static final String PESSOA_NOT_FOUND = "Pessoa nao encontrada!";
    public static final String PESSOA_ALREADY_EXISTS = "Já existe uma Pessoa com este nome";

    public static final String END = "ENDERECO";
    public static final String END_CREATION = END + "_" + INSERT;
    public static final String END_UPDATE = END +"_" + UPDATE;
    public static final String END_NOT_FOUND = "Endereço nao encontrada!";
    public static final String END_ALREADY_EXISTS = "Já existe um Endereço com este nome";
    // Preparação pra emissão fiscal (spec/modulos/emissao-fiscal/emissao-fiscal.md §10) — cMun é
    // obrigatório no XML da NF-e/NFC-e pro emitente (Estabelecimento); endereço de Pessoa PF direto
    // segue opcional.
    public static final String END_IBGE_CODIGO_OBRIGATORIO_ESTABELECIMENTO =
            "Código IBGE do município é obrigatório para endereço de Estabelecimento";

    public static final String CONTATO = "CONTATO";
    public static final String CONTATO_CREATION = CONTATO + "_" + INSERT;
    public static final String CONTATO_UPDATE = CONTATO +"_" + UPDATE;
    public static final String CONTATO_NOT_FOUND = "Contato nao encontrada!";
    public static final String CONTATO_ALREADY_EXISTS = "Já existe um Contato com este nome";

    public static final String ESTABELECIMENTO = "ESTABELECIMENTO";
    public static final String ESTABELECIMENTO_CREATION = ESTABELECIMENTO + "_" + INSERT;
    public static final String ESTABELECIMENTO_UPDATE = ESTABELECIMENTO + "_" + UPDATE;
    public static final String ESTABELECIMENTO_NOT_FOUND = "Estabelecimento nao encontrado!";
    public static final String ESTABELECIMENTO_MATRIZ_NAO_ENCONTRADA = "Matriz nao encontrada para esta Pessoa!";
    public static final String ESTABELECIMENTO_APENAS_PJ = "Apenas Pessoa Juridica pode ter Estabelecimentos!";
    public static final String ESTABELECIMENTO_PROPRIO_JA_DEFINIDO = "Este tenant ja possui um estabelecimento proprio definido!";
    public static final String ESTABELECIMENTO_MATRIZ_NAO_PODE_SER_INATIVADA = "A matriz nao pode ser inativada, pois nao e possivel criar outra em seu lugar!";
    public static final String ESTABELECIMENTO_PROPRIO_NAO_ENCONTRADO = "Estabelecimento proprio do tenant nao encontrado!";
    public static final String END_ESTABELECIMENTO_SO_PESSOA_JURIDICA = "Só pessoa jurídica tem estabelecimento: endereço de pessoa física não leva estabelecimento.";
    public static final String ESTABELECIMENTO_FILIAL_SEM_ENDERECO ="A filial não tem endereço próprio cadastrado, necessário para emitir a nota fiscal por ela.";
    public static final String ESTABELECIMENTO_EMITENTE_INVALIDO ="O estabelecimento emitente precisa ser a matriz ou uma filial da própria empresa.";
    public static final String EMISSAO_ENVIO_FALHA_GENERICA = "Falha ao enviar o documento para a emissão fiscal.";
    public static final String EMISSAO_NATUREZA_OPERACAO_VENDA ="VENDA DE MERCADORIA";
    public static final String EMISSAO_NFSE_OPCAO_SIMPLES_NAO_OPTANTE = "1";
    public static final String EMISSAO_NFSE_OPCAO_SIMPLES_ME_EPP = "3";
    public static final String EMISSAO_NFSE_REGIME_APURACAO_SIMPLES_FEDERAIS_E_MUNICIPAL_PELO_SN = "1";
    public static final String EMISSAO_NFSE_REGIME_ESPECIAL_NENHUM = "0";
    public static final String EMISSAO_NFSE_ISSQN_TRIBUTAVEL = "1";
    public static final String EMISSAO_NFSE_ISS_NAO_RETIDO = "1";
    public static final String EMISSAO_NFSE_ISS_RETIDO_TOMADOR = "2";
    public static final int EMISSAO_NFSE_DESCRICAO_MAX = 2000;
    public static final String EMISSAO_NFSE_ERRO_CRT_NAO_SUPORTADO =
            "Emissão de NFS-e ainda não suporta o regime tributário do emitente (CRT %s).";
    public static final String EMISSAO_NFSE_ERRO_SERVICOS_DISTINTOS =
            "Pedido com serviços de códigos de tributação diferentes ainda não é suportado (uma NFS-e por pedido).";
    public static final String EMISSAO_NFSE_ERRO_SEM_CODIGO_TRIBUTACAO =
            "Serviço %s sem código de tributação nacional (cTribNac) no cadastro do produto.";
    public static final String EMISSAO_DOCUMENTO_NFE = "NFE";
    public static final String EMISSAO_MODELO_NFE = "55";
    public static final int EMISSAO_TIPO_OPERACAO_SAIDA = 1;
    public static final int EMISSAO_IND_PRESENCA_OUTROS = 9;
    // Sem padrão de origem: emitir "0" para produto que não informou esconde dado faltando (NF-e errada).
    public static final String EMISSAO_PRODUTO_DADO_FISCAL_FALTANDO =
            "Produto %s sem %s no cadastro. Complete o cadastro do produto antes de emitir a nota.";
    // PIS/COFINS de regime normal vêm do snapshot (cálculo cumulativo do fiscal-service, item 7.9). Snapshot sem eles
    // (regime especial, Lucro Real, competência a partir de 01/03/2027 ou snapshot anterior ao cálculo) bloqueia a emissão.
    public static final String EMISSAO_ERRO_SNAPSHOT_SEM_PIS_COFINS =
            "Item %s: o cálculo fiscal não trouxe PIS/COFINS (regime especial, Lucro Real ou competência a partir de 01/03/2027). "
                    + "Revise o cadastro fiscal do produto antes de emitir a nota.";
    // CST 49 = outras operações de saída; no Simples Nacional PIS/COFINS vão com esse CST e valor zero (PISOutr/COFINSOutr).
    public static final String EMISSAO_CST_PIS_COFINS_SIMPLES = "49";
    public static final String EMISSAO_DADOS_PARTE_INDISPONIVEIS ="Não foi possível obter os dados do emitente ou do destinatário para emitir o documento fiscal.";
    public static final String EMISSAO_PESSOA_SEM_ENDERECO ="A pessoa não tem endereço cadastrado, necessário para emitir o documento fiscal.";

    public static final String VENDEDOR = "VENDEDOR";
    public static final String VENDEDOR_CREATION = VENDEDOR + "_" + INSERT;
    public static final String VENDEDOR_UPDATE = VENDEDOR +"_" + UPDATE;
    public static final String VENDEDOR_NOT_FOUND = "Vendedor não encontrado!";
    public static final String VENDEDOR_ALREADY_EXISTS = "Já existe um Vendedor com este nome";

    public static final String CLIENTE = "CLIENTE";
    public static final String CLIENTE_CREATION = CLIENTE + "_" + INSERT;
    public static final String CLIENTE_UPDATE = CLIENTE +"_" + UPDATE;
    public static final String CLIENTE_DELETE = CLIENTE +"_" + DELETE;
    public static final String CLIENTE_NOT_FOUND = "Cliente não encontrado!";
    public static final String CLIENTE_ALREADY_EXISTS = "Já existe um Cliente com este nome";

    public static final String PROD_CAT = "PRODUTO_CATEGORIA";
    public static final String PROD_CAT_CREATION = PROD_CAT + "_" + INSERT;
    public static final String PROD_CAT_UPDATE = PROD_CAT +"_" + UPDATE;
    public static final String PROD_CAT_NOT_FOUND = "Categoria de Produto não encontrada!";
    public static final String PROD_CAT_ALREADY_EXISTS = "Já existe uma Categoria de Produto com este nome";

    public static final String FORNECEDORES = "FORNECEDORES";
    public static final String FORNECEDORES_CREATION = FORNECEDORES + "_" + INSERT;
    public static final String FORNECEDORES_UPDATE = FORNECEDORES +"_" + UPDATE;
    public static final String FORNECEDORES_NOT_FOUND = "Fornecedor não encontrado!";
    public static final String FORNECEDORES_ALREADY_EXISTS = "Já existe um Fornecedor com este nome";
    public static final String FORNECEDORES_NOT_FOUND_ID = "Fornecedor não encontrado - id: ";

    public static final String TRANSPORTADORA = "TRANSPORTADORA";
    public static final String TRANSPORTADORA_CREATION = TRANSPORTADORA + "_" + INSERT;
    public static final String TRANSPORTADORA_UPDATE = TRANSPORTADORA +"_" + UPDATE;
    public static final String TRANSPORTADORA_NOT_FOUND = "Transportadora não encontrada!";
    public static final String TRANSPORTADORA_ALREADY_EXISTS = "Já existe uma Transportadora com este nome";

    public static final String TABELA_PRECO = "TABELA_PRECO";
    public static final String TABELA_PRECO_CREATION = TABELA_PRECO + "_" + INSERT;
    public static final String TABELA_PRECO_UPDATE = TABELA_PRECO +"_" + UPDATE;
    public static final String TABELA_PRECO_NOT_FOUND = "Tabela de Preco não encontrada!";
    public static final String TABELA_PRECO_ALREADY_EXISTS = "Já existe uma Tabela de Preco com este nome";
    public static final String TABELA_PRECO_PADRAO_ALREADY_EXISTS = "Já existe uma Tabela de Preco Padrao pra esse Tenant";
    public static final String TABELA_PRECO_VIGENCIA_INVALIDA = "Início de vigência não pode ser posterior ao fim de vigência";
    public static final String PRECO_NAO_RESOLVIDO = "Não foi possível resolver um preço para o produto informado";

    public static final String GRP_C_TABELA_PRECO = "TABELA_PRECO_GRUPO_CLIENTE";
    public static final String GRP_C_TABELA_PRECO_ASSOCIACAO = GRP_C_TABELA_PRECO+"_ASSOCIACAO";

    public static final String PRODUTO = "PRODUTO";
    public static final String PRODUTO_CREATION = PRODUTO + "_" + INSERT;
    public static final String PRODUTO_UPDATE = PRODUTO +"_" + UPDATE;
    public static final String PRODUTO_DELETE = PRODUTO +"_" + DELETE;
    public static final String PRODUTO_NOT_FOUND = "Produto não encontrado!";
    public static final String PRODUTO_ALREADY_EXISTS = "Já existe um Produto com este nome";
    // Suporte a serviço (Produto.tipo) — cadastro-service
    public static final String PRODUTO_NCM_OBRIGATORIO_MERCADORIA = "NCM é obrigatório para produto do tipo MERCADORIA";
    public static final String PRODUTO_CODIGO_SERVICO_OBRIGATORIO =
            "Código de serviço é obrigatório para produto do tipo SERVICO";
    public static final String PRODUTO_CODIGO_SERVICO_APENAS_SERVICO =
            "Código de serviço só é permitido para produto do tipo SERVICO";
    // D4 (spec/modulos/o2c-vendas/o2c-vendas.md §8) — classificação tributária IBS/CBS do serviço (Anexo VIII),
    // exigida pelo fiscal-service (MotorFiscalService) sempre que codigoServico vem preenchido.
    public static final String PRODUTO_CLASS_TRIB_OBRIGATORIO_SERVICO =
            "Classificação tributária (cClassTrib) é obrigatória para produto do tipo SERVICO";
    // NF-e (grupo UB12) exige CST e cClassTrib do IBS/CBS em todo item; origem (orig) só em mercadoria.
    public static final String PRODUTO_CLASS_TRIB_OBRIGATORIO_MERCADORIA =
            "Classificação tributária (cClassTrib) é obrigatória para produto do tipo MERCADORIA";
    public static final String PRODUTO_CST_IBS_CBS_OBRIGATORIO =
            "CST do IBS/CBS é obrigatório e deve ter 3 dígitos";
    public static final String PRODUTO_CSOSN_INVALIDO =
            "CSOSN deve ter 3 dígitos (ex.: 102)";
    // Emitente do Simples Nacional: o ICMS vai por CSOSN (não há CST de ICMS/IBS/CBS na NF-e).
    public static final String PRODUTO_CSOSN_OBRIGATORIO_SIMPLES =
            "CSOSN é obrigatório para mercadoria de empresa do Simples Nacional e deve ter 3 dígitos (ex.: 102)";
    public static final String PRODUTO_ORIGEM_OBRIGATORIA_MERCADORIA =
            "Origem da mercadoria é obrigatória para produto do tipo MERCADORIA e deve ser de 0 a 8";
    public static final String PRODUTO_CODIGO_TRIBUTACAO_NACIONAL_INVALIDO =
            "Código de tributação nacional (cTribNac) é obrigatório para produto do tipo SERVICO e deve ter 6 dígitos";
    public static final String PRODUTO_NBS_INVALIDO =
            "NBS deve ter 9 dígitos numéricos (ex.: 115011000)";
    public static final String PRODUTO_PRECO_VIGENCIA_INVALIDA =
            "Início de vigência do preço não pode ser posterior ao fim de vigência";
    public static final String PRODUTO_PRECO_VIGENCIA_SOBREPOSTA =
            "Já existe um preço vigente para esta Tabela de Preço no período informado";

    public static final String PLAN = "PLAN";
    public static final String PLAN_CREATION = PLAN + "_" + INSERT;
    public static final String PLAN_UPDATE = PLAN +"_" + UPDATE;
    public static final String PLAN_DELETE = PLAN +"_" + DELETE;
    public static final String PLAN_NOT_FOUND = "Plano não encontrado!";
    public static final String PLAN_ALREADY_EXISTS = "Já existe um Plano com este nome";

    //STATUS

    public static final String TRIAL = "TRIAL";
    public static final String CONVIDADO = "CONVIDADO";
    public static final String FOLLOWUP = "FOLLOWUP";
    public static final String ATIVADO = "ATIVADO";
    public static final String CONVERTIDO = "CONVERTIDO";
    public static final String PERDIDO = "PERDIDO";
    public static final String IGNORADO = "IGNORADO";

    // Status de webhook (billing.webhook_log)
    public static final String WEBHOOK_RECEBIDO = "RECEBIDO";
    public static final String WEBHOOK_PROCESSADO = "PROCESSADO";
    public static final String WEBHOOK_ERRO = "ERRO";

    /** Minutos em RECEBIDO após os quais um webhook é considerado preso (recovery job + gauge). */
    public static final int WEBHOOK_STUCK_MINUTES = 10;

    // Métricas Micrometer de webhook (expostas em /actuator/prometheus do billing)
    public static final String METRIC_WEBHOOK_PROCESSADO = "webhook_processado_total";
    public static final String METRIC_WEBHOOK_PENDENTE = "webhook_pendente";
    public static final String METRIC_TAG_EVENTO = "evento";
    public static final String METRIC_TAG_RESULTADO = "resultado";
    public static final String METRIC_RESULTADO_OK = "ok";
    public static final String METRIC_RESULTADO_DUPLICADO = "duplicado";
    public static final String METRIC_RESULTADO_IGNORADO = "ignorado";
    public static final String METRIC_RESULTADO_ERRO_TRANSITORIO = "erro_transitorio";
    public static final String METRIC_RESULTADO_ERRO_PERMANENTE = "erro_permanente";

    /** Segundos desde a última execução OK de um job agendado; -1 = nunca rodou com sucesso. */
    public static final String METRIC_JOB_SEGUNDOS_DESDE_OK = "job_segundos_desde_ok";
    public static final String METRIC_TAG_JOB = "job";
    public static final double METRIC_JOB_NUNCA_EXECUTADO = -1.0;

    // Tag de tenant nas métricas http.server.requests (load test estruturado do billing-service,
    // ver billing-service/loadtest/README.md). Cardinalidade só é aceitável porque o número de
    // tenants é limitado ao load test controlado — não usar tenant_id como label fora desse cenário.
    public static final String METRIC_TAG_TENANT = "tenant_id";

    //Parceiros
    public static final String PARCEIRO = "PARCEIRO";
    public static final String PARCEIRO_CREATION = PARCEIRO + "_" + INSERT;
    public static final String PARCEIRO_UPDATE = PARCEIRO +"_" + UPDATE;
    public static final String PARCEIRO_DELETE = PARCEIRO +"_" + DELETE;
    public static final String PARCEIRO_NOT_FOUND = "Parceiro não encontrado!";
    public static final String PARCEIRO_NOT_FOUND_EM = "{ERROR: Parceiro não encontrado}";
    public static final String PARCEIRO_CNPJ_ALREADY_EXISTS = "CNPJ já cadastrado";
    public static final String PARCEIRO_EMAIL_ALREADY_EXISTS = "E-mail já cadastrado";
    public static final String PARCEIRO_REFERRAL_CODE_ALREADY_EXISTS = "Código de parceiro já cadastrado";
    public static final String PARCEIRO_INACTIVATE = PARCEIRO + "_INACTIVATE";
    public static final String PARCEIRO_APPROVE = PARCEIRO + "_APPROVE";
    public static final String PARCEIRO_REJECT = PARCEIRO + "_REJECT";
    public static final String PARCEIRO_ID_NOT_FOUND = "PartnerId não encontrado no token";


    public static final String CONVITE = "CONVITE";
    public static final String CONVITE_SEND = CONVITE + "_SEND";
    public static final String CONVITE_RESEND = CONVITE + "_RESEND";
    public static final String CONVITE_NOT_FOUND = "Convite não encontrado";

    // Partner
    public static final String PARTNER = "PARTNER";
    public static final String PARTNER_LOGIN = "PARTNER_LOGIN";
    public static final String PARTNER_LOGIN_SUCCESS = PARTNER_LOGIN + "_" + SUCCESS;
    public static final String PARTNER_LOGIN_FAILED = PARTNER_LOGIN + "_" + FAILED;

    // Refresh Token
    public static final String TENANT_USER = "TENANT_USER";
    public static final String TOKEN_REFRESH = "TOKEN_REFRESH";
    public static final String TOKEN_REFRESH_SUCCESS = TOKEN_REFRESH + "_" + SUCCESS;
    public static final String TOKEN_REFRESH_REUSE = TOKEN_REFRESH + "_REUSE_DETECTED";

    // Password reset (esqueci minha senha)
    public static final String PASSWORD_RESET = "PASSWORD_RESET";
    public static final String PASSWORD_RESET_REQUESTED = PASSWORD_RESET + "_REQUESTED";
    public static final String PASSWORD_RESET_COMPLETED = PASSWORD_RESET + "_COMPLETED";
    public static final String PASSWORD_RESET_ACTOR = "password-reset";
    public static final String EMAIL_TYPE_RESET_SENHA = "RESET_SENHA";
    public static final String SENHAS_NAO_CONFEREM = "Senhas não conferem";
    public static final String SENHA_ALTERADA = "SENHA_ALTERADA";
    public static final String SENHA_ATUAL_INCORRETA = "Senha atual incorreta";
    public static final String SENHA_IGUAL_ATUAL = "A nova senha deve ser diferente da atual";
    public static final String TOKEN_INVALIDO_EXPIRADO = "Token inválido ou expirado";

    // Bootstrap da role do owner do tenant (criação inicial automática)
    public static final String SCOPE_TENANT = "TENANT";
    public static final String OWNER_ROLE_NAME = "PROPRIETARIO";
    public static final String SYSTEM_BOOTSTRAP = "system-bootstrap";

    // Proteção contra self-demotion / tenant órfão (AttributionsService)
    public static final String OWNER_ROLE_AUTO_REMOCAO =
            "Um usuário não pode remover a própria role de proprietário do tenant";
    public static final String OWNER_ROLE_ULTIMO_PROPRIETARIO =
            "Esta é a última role de proprietário do tenant — remova-a só depois de atribuir outro proprietário";
    public static final String OWNER_ROLE_CONCESSAO_NAO_AUTORIZADA =
            "Apenas um proprietário do tenant pode conceder a role de proprietário a um usuário";

    public static final String SENHA_PROPRIETARIO_SO_PELO_PROPRIO =
            "Apenas o próprio proprietário pode alterar a senha dele";

    // Teto de delegação: não se concede a uma role permissão que o próprio ator não possui
    public static final String PERMISSAO_DELEGACAO_ACIMA_DO_TETO =
            "Você não pode conceder uma permissão que você mesmo não possui";

    // Origem do cadastro (created_by)
    public static final String SELF_REGISTRATION = "self-registration";
    public static final String SELF_ACTIVATION = "self-activation";
    public static final String CRIAR_CONTA_GRATIS = "CRIAR_CONTA_GRATIS";

    // DLQ / log de erro de consumidores Kafka (audit.consumer_error_log)
    public static final String AUTH_SERVICE_NAME = "auth-service";
    public static final String TOPIC_SUBSCRIPTION_ACTIVATED = "billing.subscription.activated";
    public static final String AUTH_SERVICE_GROUP = "auth-service-group";

    // Headers de identidade injetados pelo gateway (gateway/SecurityFilter não depende de common)
    public static final String HEADER_USER_ID = "X-User-Id";
    public static final String HEADER_USER_EMAIL = "X-User-Email";
    public static final String HEADER_TENANT_ID = "X-Tenant-Id";
    public static final String HEADER_IS_OWNER = "X-Is-Owner";
    public static final String HEADER_PARTNER_ID = "X-Partner-Id";
    public static final String HEADER_AUTHORITIES = "X-Authorities";
    // Segredo compartilhado gateway -> serviços internos (cadastro/partner/billing), prova de que
    // a request passou pelo gateway e não bateu direto no serviço (issue #62)
    public static final String HEADER_INTERNAL_SECRET = "X-Internal-Secret";
    // Authority concedida a quem apresenta o segredo interno válido (ex.: proxy do painel de diagnóstico -> /actuator/loggers)
    public static final String AUTHORITY_INTERNAL = "INTERNAL";

    // ── Parâmetros de emissão globais da plataforma (tela do portal admin, issue #110) ──
    public static final String PARAMETRO_NFSE_VERSAO_LEIAUTE = "NFSE_VERSAO_LEIAUTE";
    public static final String PARAMETRO_NFSE_SEFIN_HOMOLOGACAO = "NFSE_SEFIN_HOMOLOGACAO";
    public static final String PARAMETRO_NFSE_SEFIN_PRODUCAO = "NFSE_SEFIN_PRODUCAO";
    public static final String PARAMETRO_EMISSAO_AMBIENTE = "EMISSAO_AMBIENTE";
    public static final String PARAMETRO_VERSAO_LEIAUTE_REGEX = "\\d\\.\\d{2}";
    /** A chamada ao Sefin leva o certificado A1 do emitente: só https e só domínio do ADN. */
    public static final String PARAMETRO_SEFIN_DOMINIO = ".nfse.gov.br";
    public static final String PARAMETRO_ERRO_VERSAO = "Versão do leiaute inválida: use o formato 1.02.";
    public static final String PARAMETRO_ERRO_URL = "URL do Sefin inválida: use https em um endereço terminado em .nfse.gov.br.";
    public static final String PARAMETRO_ERRO_AMBIENTE = "Ambiente inválido: use HOMOLOGACAO ou PRODUCAO.";
    public static final String AUDIT_ACTION_UPDATE_PARAMETRO_EMISSAO = "UPDATE_PARAMETRO_EMISSAO";
    public static final String TARGET_TYPE_PARAMETRO_EMISSAO = "PARAMETRO_EMISSAO";
    public static final String HEADER_ASAAS_ACCESS_TOKEN = "asaas-access-token";
    // Eventos de chave de API do Asaas (ACCESS_TOKEN_CREATED/EXPIRING_SOON/EXPIRED/DISABLED/...) recebidos pelo auth-service
    public static final String ASAAS_EVENT_ACCESS_TOKEN_PREFIX = "ACCESS_TOKEN_";
    public static final String ASAAS_EVENT_ACCESS_TOKEN_EXPIRING_SOON = "ACCESS_TOKEN_EXPIRING_SOON";
    public static final String ASAAS_EVENT_ACCESS_TOKEN_EXPIRED = "ACCESS_TOKEN_EXPIRED";
    public static final String ASAAS_EVENT_ACCESS_TOKEN_DISABLED = "ACCESS_TOKEN_DISABLED";
    public static final String ASAAS_EVENT_ACCESS_TOKEN_DELETED = "ACCESS_TOKEN_DELETED";
    public static final String SEVERITY_CRITICAL = "CRITICO";
    public static final String SEVERITY_WARNING = "ATENCAO";
    public static final String SEVERITY_INFO = "INFO";
    public static final String HEADER_CORRELATION_ID = "X-Correlation-ID";

    // Chave do MDC que carrega o correlationId em toda a thread da requisição (log + corpo de erro).
    public static final String MDC_CORRELATION_ID = "correlationId";

    // Jobs agendados do billing (runner de diagnóstico #5) — chaves e status persistidos em
    // billing.job_execution. As chaves batem com as usadas na tela de jobs do admin.
    public static final String JOB_KEY_RECONCILIATION = "reconciliation";
    public static final String JOB_KEY_WEBHOOK_RECOVERY = "webhook-recovery";
    public static final String JOB_KEY_DUNNING = "dunning";
    public static final String JOB_KEY_COMMISSION_PAYOUT = "commission-payout";
    // Jobs de trial do auth (schedulers D+10/D+15) — persistidos em auth.job_execution
    public static final String JOB_KEY_TRIAL_D10 = "trial-d10";
    public static final String JOB_KEY_TRIAL_D15 = "trial-d15";
    public static final String JOB_STATUS_RUNNING = "EXECUTANDO";
    public static final String JOB_STATUS_OK = "OK";
    public static final String JOB_STATUS_ERROR = "ERRO";

    // emissao-fiscal-service — Etapa 1 (spec/modulos/emissao-fiscal/emissao-fiscal.md §3)
    public static final String JOB_KEY_CERTIFICADO_VENCIMENTO = "certificado-vencimento";
    public static final String JOB_KEY_OUTBOX_PUBLICACAO = "outbox-publicacao";
    public static final String AUDIT_ACTION_ALERTA_VENCIMENTO_CERTIFICADO = "ALERTA_VENCIMENTO_CERTIFICADO";
    public static final String TARGET_TYPE_CERTIFICADO_DIGITAL = "CERTIFICADO_DIGITAL";
    public static final String EMISSAO_DOCUMENTO_EVENTO_TOPIC = "emissao.documento.evento";

    // emissao-fiscal-service — Etapa 2, guardas do POST /emissao/documentos
    // (spec/modulos/emissao-fiscal/emissao-fiscal.md §3 itens 9 e 11; NT 2025.002 v1.51, cronograma CRT 3)
    public static final String EMISSAO_CRT_REGIME_NORMAL = "3";
    public static final String EMISSAO_CRT_SIMPLES_NACIONAL = "1";
    // NF-e de emitente do Simples Nacional (spec/modulos/emissao-fiscal/nfe-simples-nacional.md): ICMS por CSOSN.
    // 102/103/300/400 saem como ICMSSN102 (sem crédito, sem destaque); 500 (ST já retida) como ICMSSN500.
    public static final java.util.Set<String> EMISSAO_CSOSN_SEM_CREDITO = java.util.Set.of("102", "103", "300", "400");
    public static final String EMISSAO_CSOSN_ST_RETIDO = "500";
    public static final String EMISSAO_IND_IE_DEST_NAO_CONTRIBUINTE = "9";
    public static final int EMISSAO_IND_FINAL_CONSUMIDOR_FINAL = 1;
    public static final String EMISSAO_TRIBUTO_ICMS_ST = "ICMS-ST";
    public static final String EMISSAO_TRIBUTO_IPI = "IPI";
    public static final String EMISSAO_TRIBUTO_FCP = "FCP";
    public static final String EMISSAO_TRIBUTO_DIFAL = "DIFAL";
    public static final String EMISSAO_ERRO_DOCUMENTO_NAO_SUPORTADO =
            "Tipo de documento '%s' inválido ou ainda não suportado. Por ora só a NF-e (NFE) é emitida.";
    public static final String EMISSAO_ERRO_NFSE_SEM_MUNICIPIO =
            "Pedido de NFS-e sem o município do emissor. Informe o código IBGE no endereço do prestador.";
    public static final String EMISSAO_ERRO_NFSE_PROVEDOR_INDISPONIVEL =
            "Provedor de NFS-e '%s' não está disponível neste serviço.";
    /** Tipo de inscrição federal no id da DPS (1 = CPF, 2 = CNPJ). A CONFIRMAR em homologação: não consta nas planilhas. */
    public static final String NFSE_TIPO_INSCRICAO_CNPJ = "2";
    public static final String NFSE_EMITENTE_DPS_PRESTADOR = "1";
    /** indTotTrib = 0: o emitente opta por não informar valor aproximado de tributos. A CONFIRMAR para ME/EPP. */
    public static final String NFSE_IND_TOT_TRIB_NAO_INFORMA = "0";
    public static final int NFSE_MENSAGEM_MAX = 500;
    // finNFSe (NT 009, leiaute 1.02): 0 = NFS-e regular.
    public static final String NFSE_FINALIDADE_REGULAR = "0";
    // indDest (leiaute 1.02): 0 = o destinatário é o próprio tomador/adquirente.
    public static final String NFSE_IND_DEST_PROPRIO_TOMADOR = "0";
    public static final String NFSE_VERSAO_APLICATIVO = "ERP-VSD-1.0";
    public static final String NFSE_CODIGO_EVENTO_CANCELAMENTO = "101101";
    public static final String NFSE_DESCRICAO_EVENTO_CANCELAMENTO = "Cancelamento de NFS-e";
    /** cMotivo 9 = "Outros" (1 = erro na emissão, 2 = serviço não prestado); o texto livre vai em xMotivo. */
    public static final String NFSE_MOTIVO_CANCELAMENTO_OUTROS = "9";
    public static final int NFSE_MOTIVO_CANCELAMENTO_MIN = 15;
    public static final int NFSE_MOTIVO_CANCELAMENTO_MAX = 255;
    public static final String EMISSAO_ERRO_NFSE_MOTIVO_CANCELAMENTO =
            "O motivo do cancelamento deve ter entre 15 e 255 caracteres.";
    public static final String EMISSAO_ERRO_NFSE_SEM_CHAVE =
            "A NFS-e ainda não foi autorizada (sem chave de acesso); não há o que cancelar.";
    public static final String EMISSAO_ERRO_NFSE_CERTIFICADO_RECUSADO =
            "O Emissor Nacional recusou o certificado digital (HTTP %d). Confira a validade, a cadeia ICP-Brasil e o cadastro do prestador.";
    public static final String EMISSAO_ERRO_NFSE_DANFSE_INDISPONIVEL =
            "A representação gráfica (DANFS-e) ainda não está disponível neste serviço.";
    public static final String EMISSAO_ERRO_NFSE_CANCELAMENTO_NAO_PERMITIDO =
            "Só uma NFS-e autorizada pode ser cancelada.";
    public static final String EMISSAO_ERRO_NFSE_CANCELAMENTO_RECUSADO =
            "O provedor recusou o cancelamento: %s";
    public static final String EMISSAO_ERRO_NFSE_PRODUCAO_SEM_DANFSE =
            "Emissão de NFS-e em produção ainda não liberada: a DANFS-e não está disponível.";
    public static final String EMISSAO_ERRO_NFSE_MEI_NAO_SUPORTADO =
            "Emissão de NFS-e para MEI ainda não é suportada.";
    public static final String EMISSAO_ERRO_NFSE_SIMPLES_SEM_REGIME_APURACAO =
            "Prestador ME/EPP do Simples Nacional deve informar o regime de apuração dos tributos.";
    public static final String EMISSAO_ERRO_NFSE_ALIQUOTA_OBRIGATORIA =
            "Prestador fora do Simples Nacional deve informar a alíquota do ISSQN quando o serviço é tributável.";
    public static final String EMISSAO_ERRO_NFSE_COMPETENCIA_FUTURA =
            "A competência da NFS-e não pode ser uma data futura.";
    public static final String EMISSAO_ERRO_AMBIENTE_INVALIDO =
            "Ambiente '%s' inválido. Use HOMOLOGACAO ou PRODUCAO.";
    public static final String EMISSAO_ERRO_CRT_NAO_SUPORTADO =
            "Emitente com CRT %s ainda não é suportado. Por ora só o Regime Normal (CRT 3) e o "
                    + "Simples Nacional (CRT 1) emitem NF-e; Simples com excesso de sublimite (CRT 2) e MEI (CRT 4) não.";
    public static final String EMISSAO_ERRO_CSOSN_NAO_SUPORTADO =
            "Item %d: CSOSN %s não é suportado na NF-e. Informe 102, 103, 300, 400 ou 500 no cadastro do produto.";
    public static final String EMISSAO_ERRO_EMITENTE_SEM_IE =
            "Emitente sem Inscrição Estadual (contribuinte exclusivo de IBS/CBS) ainda não é suportado na emissão.";
    public static final String EMISSAO_ERRO_TOTAL_DIVERGENTE =
            "O valorTotal informado (%s) não confere com a soma dos itens (%s).";
    public static final String EMISSAO_ERRO_PIS_COFINS_AUSENTE =
            "Item %d: PIS/COFINS é obrigatório em NF-e de produto (Regime Normal) e não foi informado. "
                    + "Este serviço não calcula PIS/COFINS; envie CST e valores no snapshot fiscal do item.";
    public static final String EMISSAO_ERRO_TRIBUTO_NAO_SUPORTADO =
            "Item %d: %s ainda não é suportado na emissão. A nota não pode ser emitida sem o valor devido.";
    public static final String EMISSAO_ERRO_DIFAL_OPERACAO_INTERESTADUAL =
            "Operação interestadual para consumidor final não contribuinte exige DIFAL/FCP, "
                    + "que ainda não é suportado na emissão. A nota não pode ser emitida sem o valor devido.";
    public static final String EMISSAO_ERRO_CERTIFICADO_AUSENTE =
            "Nenhum certificado digital ativo cadastrado para o emitente informado.";
    public static final String EMISSAO_ERRO_CERTIFICADO_VENCIDO =
            "O certificado digital do emitente está vencido. Envie um certificado válido.";
    public static final String EMISSAO_ERRO_CERTIFICADO_CNPJ_DIVERGENTE =
            "O CNPJ do certificado digital (%s) não confere com o CNPJ do emitente informado.";
    // Trava de posse (assinatura/transmissão): nunca revela de quem é o certificado nem o outro tenant.
    public static final String EMISSAO_ERRO_CERTIFICADO_DE_OUTRO_TENANT =
            "O certificado digital localizado não pertence ao emitente deste documento. A emissão foi bloqueada.";
    public static final String EMISSAO_ERRO_DOCUMENTO_NAO_ENCONTRADO = "Documento fiscal não encontrado.";
    public static final String EMISSAO_ERRO_CST_ICMS_NAO_SUPORTADO =
            "Item %d: CST de ICMS '%s' ainda não é suportado na emissão. Suportados: 00, 20, 40, 41 e 50.";
    public static final String EMISSAO_ERRO_ICMS_CAMPO_AUSENTE =
            "Item %d: o CST de ICMS %s exige base de cálculo, alíquota e valor do ICMS no snapshot fiscal"
                    + " (e percentual de redução da base no CST 20).";
    public static final String EMISSAO_ERRO_PIS_COFINS_BASE_AUSENTE =
            "Item %d: PIS/COFINS com CST %s exige base de cálculo e alíquota no snapshot fiscal.";
    public static final String EMISSAO_ERRO_IBS_CBS_AUSENTE =
            "Item %d: IBS/CBS é obrigatório para emitente em Regime Normal e faltam campos no snapshot fiscal "
                    + "(base de cálculo, alíquotas e valores de IBS UF/município e CBS).";
    public static final String EMISSAO_ERRO_REDUCAO_IBS_CBS_NAO_SUPORTADA =
            "Item %d: redução de alíquota de IBS/CBS ainda não é suportada na emissão.";

    // Falha do passo assíncrono de assinatura (spec/modulos/emissao-fiscal/emissao-fiscal.md §3 item 10):
    // falha de sistema é retentada com backoff exponencial (10s, 20s, 40s, 80s) até o limite; falha de
    // negócio (ex. certificado ausente/vencido) vai pra ERRO na 1ª tentativa — repetir não resolve.
    public static final int EMISSAO_ASSINATURA_MAX_TENTATIVAS = 5;
    public static final long EMISSAO_ASSINATURA_BACKOFF_BASE_SEGUNDOS = 10;
    public static final String EMISSAO_ERRO_ASSINATURA_INTERNO =
            "Falha interna ao assinar o documento. A equipe técnica foi avisada.";
    public static final String EMISSAO_ERRO_RETORNO_SEFAZ_INVALIDO =
            "Retorno da SEFAZ em formato inesperado.";
    // Alerta operacional: o emissao-fiscal-service não envia e-mail (não tem SMTP e é vendável por fora);
    // publica este evento e quem tem SMTP (auth-service) entrega ao responsável técnico do SYAX.
    public static final String EMISSAO_ALERTA_OPERACIONAL_TOPIC = "emissao.alerta.operacional";
    public static final String EMISSAO_EVENTO_ALERTA_OPERACIONAL = "ALERTA_OPERACIONAL";
    public static final String EMISSAO_ALERTA_TIPO_DOCUMENTO_EM_ERRO = "DOCUMENTO_EM_ERRO";

    // Transmissão à SEFAZ (spec/modulos/emissao-fiscal/emissao-fiscal.md §3 item 10, Etapa 2 Fatia 4).
    // Timeout/erro de rede nunca reenvia às cegas: consulta por chave antes (cStat 217 = SEFAZ não recebeu).
    public static final int EMISSAO_TRANSMISSAO_MAX_TENTATIVAS = 5;
    public static final long EMISSAO_TRANSMISSAO_BACKOFF_BASE_SEGUNDOS = 10;
    public static final long EMISSAO_TRANSMISSAO_ESPERA_LOTE_SEGUNDOS = 5;
    public static final String EMISSAO_ERRO_TRANSMISSAO_INTERNO =
            "Falha interna ao transmitir o documento. A equipe técnica foi avisada.";
    public static final String EMISSAO_ERRO_TRANSMISSAO_SEM_RESPOSTA =
            "A SEFAZ não respondeu ao documento após várias tentativas. A equipe técnica foi avisada.";
    public static final String EMISSAO_ERRO_NFSE_SEM_RESPOSTA =
            "O provedor da NFS-e não respondeu ao documento após várias tentativas. A equipe técnica foi avisada.";
    public static final String NFE_CSTAT_LOTE_RECEBIDO = "103";
    public static final String NFE_CSTAT_LOTE_EM_PROCESSAMENTO = "105";
    public static final String NFE_CSTAT_LOTE_PROCESSADO = "104";
    public static final String NFE_CSTAT_DUPLICIDADE = "204";
    public static final String NFE_CSTAT_NAO_CONSTA_NA_BASE = "217";
    public static final java.util.Set<String> NFE_CSTAT_AUTORIZADA = java.util.Set.of("100", "150");
    public static final java.util.Set<String> NFE_CSTAT_DENEGADA = java.util.Set.of("110", "301", "302", "303");

    public static final String EMISSAO_METRICA_DOCUMENTOS = "emissao_documentos";

    // Reconciliação: TRANSMITIDO sem desfecho além da janela vai pra ERRO e avisa (spec §3 item 10).
    public static final long EMISSAO_RECONCILIACAO_JANELA_MINUTOS = 30;
    public static final String EMISSAO_ERRO_TRANSMITIDO_SEM_DESFECHO =
            "A SEFAZ não devolveu o resultado do documento no prazo. Confira a situação pela chave de acesso no portal da SEFAZ.";

    // NF-e 4.00 — valores fixos do leiaute nesta etapa (spec/modulos/emissao-fiscal/emissao-fiscal.md §5)
    public static final String NFE_VERSAO_LEIAUTE = "4.00";
    public static final String NFE_MODELO_55 = "55";
    public static final String NFE_VER_PROC = "erp-vsd-emissao-1.0";
    public static final String NFE_SEM_GTIN = "SEM GTIN";
    /** indIntermed 0 = operação sem intermediador (site ou plataforma própria). */
    public static final String NFE_SEM_INTERMEDIADOR = "0";
    public static final String NFE_MOD_BC_VALOR_OPERACAO = "3";
    public static final String NFE_PAGAMENTO_SEM_PAGAMENTO = "90";
    public static final String NFE_FRETE_SEM_OCORRENCIA = "9";
    // Ambiente de homologação: textos exigidos pela SEFAZ no xNome do destinatário (máx. 60) e no xProd do
    // 1º item (máx. 120). NÃO confirmados no Anexo I — se a SEFAZ rejeitar em homologação, o xMotivo indica a regra.
    public static final String NFE_TEXTO_HOMOLOGACAO_DESTINATARIO = "NF-E EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";
    public static final String NFE_TEXTO_HOMOLOGACAO_PRODUTO = "NOTA FISCAL EMITIDA EM AMBIENTE DE HOMOLOGACAO - SEM VALOR FISCAL";

    // Regime tributário do emitente (motor fiscal — Fin.md §1.4)
    public static final String REGIME_MEI = "MEI";
    public static final String REGIME_SIMPLES_NACIONAL = "SIMPLES_NACIONAL";
    public static final String REGIME_LUCRO_PRESUMIDO = "LUCRO_PRESUMIDO";
    public static final String REGIME_LUCRO_REAL = "LUCRO_REAL";

    // Regimes de fiscal.regime_dif_ncm que o motor trata por NOME, não só pelo percentual de
    // redução (§1.4.2 Passo 2). Os demais (ANEXO_*) entram só pelo percentual_reducao da linha.
    public static final String REGIME_DIF_PADRAO = "PADRAO";
    public static final String REGIME_DIF_MONOFASICO = "MONOFASICO";

    // Códigos de erro do motor fiscal (Fin.md §1.4.9)
    public static final String FISCAL_CFOP_NAO_ENCONTRADO = "FISCAL_CFOP_NAO_ENCONTRADO";
    public static final String FISCAL_REGIME_SEM_ALIQUOTA_CBS = "FISCAL_REGIME_SEM_ALIQUOTA_CBS";
    public static final String FISCAL_NCM_NAO_ENCONTRADO = "FISCAL_NCM_NAO_ENCONTRADO";
    // Nao ha aliquota de IBS para a data de competencia. Substituiu o antigo
    // FISCAL_MUNICIPIO_SEM_ALIQUOTA_IBS: desde o fiscal-023 existe a linha de REFERENCIA nacional
    // ('0000000') cobrindo 2026-2033, entao municipio sem linha propria calcula normalmente e o que
    // resta descoberto e o ANO — ex. 2035, fora da curva publicada pelo Senado.
    public static final String FISCAL_VIGENCIA_SEM_COBERTURA = "FISCAL_VIGENCIA_SEM_COBERTURA";
    public static final String FISCAL_SPLIT_SEM_FORMA_PAGAMENTO = "FISCAL_SPLIT_SEM_FORMA_PAGAMENTO";
    // Produto (ncm) e serviço (codigoServico) são mutuamente exclusivos: errar isso muda o destino
    // do IBS e o regime aplicado — é erro de entrada, nunca tributo calculado no escuro.
    public static final String FISCAL_NCM_OU_SERVICO_OBRIGATORIO = "FISCAL_NCM_OU_SERVICO_OBRIGATORIO";
    public static final String FISCAL_NCM_E_SERVICO_CONFLITANTES = "FISCAL_NCM_E_SERVICO_CONFLITANTES";
    public static final String FISCAL_CCLASSTRIB_OBRIGATORIO = "FISCAL_CCLASSTRIB_OBRIGATORIO";
    public static final String FISCAL_CCLASSTRIB_INVALIDO_PARA_SERVICO = "FISCAL_CCLASSTRIB_INVALIDO_PARA_SERVICO";
    // NFS-e é documento de serviço; NF-e/NFC-e, de produto. Documento trocado muda o destino do
    // IBS (local da prestação x município do destinatário) — erro de entrada, nunca fallback.
    public static final String FISCAL_TIPO_DOCUMENTO_INCOMPATIVEL = "FISCAL_TIPO_DOCUMENTO_INCOMPATIVEL";
    // Desconto incondicional não pode zerar nem inverter a operação: base <= 0 é erro de entrada.
    public static final String FISCAL_DESCONTO_MAIOR_QUE_OPERACAO = "FISCAL_DESCONTO_MAIOR_QUE_OPERACAO";

    // Aviso do fallback para PADRAO: o codigo nao tem linha de regime, entao o motor tributa com
    // aliquota cheia e SEGUE (nao bloqueia). Vai para o log (WARN) e para a memoria de calculo —
    // quem consome precisa saber que o numero saiu de dado faltando, nao de regra fiscal.
    // Placeholders: 1o o tipo do codigo (NCM / cClassTrib), 2o o codigo em si.
    public static final String FISCAL_AVISO_REGIME_PADRAO =
            "AVISO: sem regime cadastrado para %s '%s' — tributado com alíquota CHEIA (PADRAO). "
                    + "Se o item é desonerado pela LC 214, falta carga fiscal";
    public static final String FISCAL_TIPO_CODIGO_NCM = "NCM";
    public static final String FISCAL_TIPO_CODIGO_CCLASSTRIB = "cClassTrib";

    // Produto cujo cClassTrib declarado no documento venceu o regime do NCM (principio da
    // especialidade — ver MotorFiscalService#regimeDoItem). Vai so para a memoria de calculo: nao e
    // anomalia, e a via legitima de o contribuinte afirmar que o item atende a descricao do anexo
    // mais benefico. Placeholders: regime aplicado, cClassTrib declarado, NCM preterido.
    public static final String FISCAL_MEMORIA_CCLASSTRIB_VENCE_NCM =
            "Regime %s: cClassTrib '%s' declarado no documento prevalece sobre o NCM '%s' "
                    + "(princípio da especialidade, §1.4.4)";

    // Codigo IBGE sentinela da linha-base de fiscal.aliq_ibs_municipio: a aliquota de REFERENCIA
    // (fixada pelo Senado) e uniforme por tipo de ente, entao ela vive numa linha por ano em vez de
    // ser replicada nos 5.570 municipios. Municipio com aliquota PROPRIA tem linha propria e vence.
    // Nao existe municipio com codigo '0000000', logo nao colide com a UNIQUE (ibge, ano).
    public static final String FISCAL_IBGE_REFERENCIA_NACIONAL = "0000000";

    // Codigo NCM/NBS sentinela da linha-base de fiscal.matriz_tributaria (fatia 3b): a aliquota
    // INTERNA geral do ICMS e carregada uma vez por UF (27 linhas), nao por NCM — excecoes por
    // produto entram como override so quando um cliente real reclamar. 8 digitos (nao 7, que e o
    // sentinela de municipio acima) porque o NCM tem 8 digitos e o NBS tem 9.
    public static final String FISCAL_NCM_NBS_FALLBACK = "00000000";

    // Aviso do fallback para a aliquota de referencia: o municipio de destino nao tem linha propria,
    // entao o motor usa a referencia e SEGUE (nao bloqueia — a referencia e a aliquota legal de quem
    // nao legislou a propria). Se o ente legislou e a carga nao tem, o imposto sai errado: por isso
    // o aviso vai pro log (WARN) e pra memoria de calculo. Placeholder: o codigo IBGE do destino.
    public static final String FISCAL_AVISO_ALIQUOTA_REFERENCIA =
            "AVISO: município '%s' sem alíquota IBS própria cadastrada — aplicada a alíquota de "
                    + "REFERÊNCIA nacional. Confirme se o ente publicou alíquota própria";

    // Valores aceitos em MotorFiscalRequest.tipoDocumento (Fin.md §1.4.10). CT-e fica FORA da
    // coerência produto x serviço: transporte tem regra própria que o motor ainda não trata.
    public static final String FISCAL_TIPO_DOC_NFE = "NFe";
    public static final String FISCAL_TIPO_DOC_NFCE = "NFCe";
    public static final String FISCAL_TIPO_DOC_NFSE = "NFSe";

    // Linha da memória de cálculo da base composta (LC 214 art. 12, §2º): frete, seguro e demais
    // despesas acessórias ENTRAM na base; desconto incondicional SAI. Só é emitida quando algum
    // componente vem no request — sem eles o valor da operação já É a base e a linha seria ruído.
    // Placeholders, na ordem: tributável, operação, frete, seguro, acessórias, desconto.
    public static final String FISCAL_MEMORIA_BASE_COMPOSTA =
            "Valor tributável: %s (operação %s + frete %s + seguro %s + acessórias %s - desconto %s)";

    // Origem do produto (MotorFiscalRequest.origemProduto). O tratamento da Zona Franca de Manaus
    // (LC 214) NÃO está implementado: o motor tributa como nacional e AVISA — mesmo padrão do
    // aviso de PADRAO, porque o erro é contra o contribuinte e não pode sair calado.
    public static final String FISCAL_ORIGEM_ZFM = "ZFM";
    public static final String FISCAL_AVISO_ORIGEM_ZFM =
            "AVISO: origem 'ZFM' informada — tratamento da Zona Franca de Manaus não implementado; "
                    + "item tributado como NACIONAL";

    // Fatia 3c — legado (ICMS/ISS) durante a transição 2026-2033 (spec/fiscal/motor-fiscal-proximos-passos.md §3)
    // Produto sem UF de origem/destino DURANTE A TRANSICAO: sem elas a matriz de ICMS nao tem como
    // resolver a aliquota interna. So exigido quando ha ICMS remanescente (pctRemanescente > 0) —
    // em 2033 (regime permanente) a checagem nem roda.
    public static final String FISCAL_UF_OBRIGATORIA_TRANSICAO = "FISCAL_UF_OBRIGATORIA_TRANSICAO";
    // Nenhuma linha na matriz (nem tenant, nem nacional, nem fallback) para o par de UF/NCM: o
    // motor devolve 400 em vez de assumir ICMS zero — mesmo princípio de FISCAL_VIGENCIA_SEM_COBERTURA.
    public static final String FISCAL_ICMS_SEM_COBERTURA = "FISCAL_ICMS_SEM_COBERTURA";
    // Idem para ISS: nem o município nem a referência nacional tem linha para o item.
    public static final String FISCAL_ISS_SEM_COBERTURA = "FISCAL_ISS_SEM_COBERTURA";

    // Interestadual (Resolução do Senado 22/89 + 13/2012) é regra FIXA sobre lista de UF, não dado
    // que muda (comentário de fiscal-schema-011.yaml) — por isso não mora na matriz_tributaria.
    // 7% quando origem é Sul/Sudeste (exceto ES) e destino é Norte/Nordeste/Centro-Oeste ou ES;
    // 12% nos demais pares de UF diferentes.
    public static final java.util.Set<String> FISCAL_UF_SUL_SUDESTE_SEM_ES =
            java.util.Set.of("SP", "RJ", "MG", "PR", "SC", "RS");
    public static final BigDecimal FISCAL_ICMS_INTERESTADUAL_REDUZIDA = new BigDecimal("7");
    public static final BigDecimal FISCAL_ICMS_INTERESTADUAL_GERAL = new BigDecimal("12");
    // Resolução do Senado 13/2012: 4% em bem importado (issue #103) — antes só avisava e caía na
    // alíquota padrão; AliquotaInterestadual.de() agora calcula de verdade (ponytail: ignora a
    // nuance de conteúdo de importação ≤ 40%, origens 3/5/8 da NF-e, que o cadastro não modela).
    public static final String FISCAL_ORIGEM_ESTRANGEIRO = "ESTRANGEIRO";
    public static final BigDecimal FISCAL_ICMS_INTERESTADUAL_IMPORTADO = new BigDecimal("4");

    // Fase B (issue #103) — DIFAL/FCP de venda interestadual a consumidor final NÃO CONTRIBUINTE
    // do ICMS (EC 87/2015 + LC 190/2022 + Convênio ICMS 236/2021). Valores da NF-e (indFinal:
    // "0"|"1"; indIEDest: "1" contribuinte | "2" contribuinte isento | "9" não contribuinte).
    public static final String FISCAL_IND_FINAL_NORMAL = "0";
    public static final String FISCAL_IND_FINAL_CONSUMIDOR_FINAL = "1";
    public static final String FISCAL_IND_IE_DEST_CONTRIBUINTE = "1";
    public static final String FISCAL_IND_IE_DEST_NAO_CONTRIBUINTE = "9";
    // Indicadores obrigatórios em TODA saída de produto interestadual — sem eles não dá pra
    // distinguir "sem DIFAL" de "esqueceram" (combinação que já dava 400 antes do #103, achado 2.2).
    public static final String FISCAL_DESTINATARIO_INDICADORES_OBRIGATORIOS =
            "FISCAL_DESTINATARIO_INDICADORES_OBRIGATORIOS";
    // UF de destino sem linha vigente em fiscal.difal_uf — nunca assume base única calado.
    public static final String FISCAL_DIFAL_SEM_COBERTURA = "FISCAL_DIFAL_SEM_COBERTURA";
    // fiscal.difal_uf.metodo_base — os dois métodos de cálculo do Convênio ICMS 236/2021 (§5.4 de
    // spec/fiscal/pis-cofins-difal-calculo.md).
    public static final String FISCAL_DIFAL_METODO_BASE_UNICA = "UNICA";
    public static final String FISCAL_DIFAL_METODO_BASE_DUPLA = "DUPLA";
    // Partilha 100% para a UF de destino desde 2019 (ADCT art. 99) — constante, não tabela;
    // valorIcmsUfRemetente sai sempre 0.
    public static final BigDecimal FISCAL_DIFAL_PARTILHA_DESTINO_INTEGRAL = new BigDecimal("100");
    // A cobrança de CBS, IBS novo e IS começa em 01/03/2027; até a véspera PIS/COFINS seguem devidos.
    // fiscal.transicao_ano é por ano, então o corte dentro de 2027 é aplicado pelo motor.
    public static final java.time.LocalDate FISCAL_INICIO_COBRANCA_REFORMA = java.time.LocalDate.of(2027, 3, 1);
    // PIS/COFINS ainda vigentes (até 28/02/2027): por decisão de escopo (item 7.9), o motor nunca calcula
    // o tributo — não é dado faltando. O art. 348 da LC 214/2025 dispensa o recolhimento de
    // IBS/CBS no ano de teste para quem cumprir as obrigações acessórias (§1º) e exige PIS/COFINS
    // integral do mesmo jeito (§2º); só o contribuinte que descumprir recolhe IBS/CBS e compensa
    // contra PIS/COFINS — cálculo de apuração multi-competência, fora do escopo de uma nota isolada.
    // Atualização (6/12/2026): o motor passa a calcular o valor da NOTA para Lucro Presumido em produto
    // (spec/fiscal/pis-cofins-difal-calculo.md §4); o aviso abaixo só sai nos demais casos até 28/02/2027.
    public static final String FISCAL_AVISO_PIS_COFINS_APURACAO_EXTERNA =
            "AVISO: PIS/COFINS ainda vigentes nesta competência (art. 348 da LC 214/2025) e não calculados "
                    + "pelo motor para este caso — recolhimento e eventual compensação com IBS/CBS são apurados fora do motor fiscal";
    public static final String FISCAL_AVISO_PIS_COFINS_REGIME_ESPECIAL =
            "AVISO: PIS/COFINS não calculados — item declarado em regime especial (monofásico/alíquota zero); "
                    + "informe CST e valores à parte";
    public static final String FISCAL_MEMORIA_PIS_COFINS_CUMULATIVO =
            "PIS/COFINS cumulativo (Lucro Presumido, base = valor − ICMS, Tema 69 STF; assumido regime básico): "
                    + "PIS %s | COFINS %s";
    // Lei 9.715/1998 e Lei 9.718/1998; CST 01 = operação tributável com alíquota básica.
    public static final BigDecimal FISCAL_PIS_CUMULATIVO_PCT = new BigDecimal("0.65");
    public static final BigDecimal FISCAL_COFINS_CUMULATIVO_PCT = new BigDecimal("3.00");
    public static final String FISCAL_CST_PIS_COFINS_TRIBUTAVEL_BASICA = "01";

    // Base de IBS/CBS sem os tributos legados (LC 214/2025 art. 12 — PENDENTE de confirmação do
    // contador; flag fiscal.base-ibs-cbs.excluir-tributos-legado, default desligado). Placeholders:
    // base resultante, ICMS, ISS, PIS, COFINS excluídos.
    public static final String FISCAL_MEMORIA_BASE_SEM_LEGADO =
            "Base IBS/CBS sem tributos legados (LC 214 art. 12): %s (excluídos ICMS %s, ISS %s, PIS %s, COFINS %s)";

    // POST /fiscal/calcular-documento — rateio do cabeçalho (frete/seguro/outras/desconto) nos itens.
    // Componente informado no cabeçalho E no item é ambíguo (duplicaria o valor) — 400.
    public static final String FISCAL_DOCUMENTO_COMPONENTE_DUPLICADO = "FISCAL_DOCUMENTO_COMPONENTE_DUPLICADO";
    public static final String FISCAL_MEMORIA_RATEIO_DOCUMENTO =
            "Rateio do cabeçalho do documento: frete %s, seguro %s, outras despesas %s, desconto %s";

    // Fatia 3e — retenção na fonte (ISS/IRRF/CSRF/INSS), dentro do motor (spec §3, decisão de
    // 30/07/2026). Tributo de fiscal.retencao_config; mesmos valores de Constants.TRIBUTO_*.
    public static final String TRIBUTO_IRRF = "IRRF";
    public static final String TRIBUTO_CSRF = "CSRF"; // PIS/COFINS/CSLL retidos de forma unificada (IN RFB 1234/2012)
    public static final String TRIBUTO_INSS = "INSS"; // cessão de mão de obra/empreitada (IN RFB 971/2009)
    // Retenção só existe em operação de serviço: produto não tem ISS, e IRRF/CSRF/INSS aqui são
    // sobre pagamento de serviço a PJ. Declarar retenção numa nota de produto é erro de entrada.
    public static final String FISCAL_RETENCAO_APENAS_SERVICO = "FISCAL_RETENCAO_APENAS_SERVICO";
    // Tributo declarado (reterIrrf/reterCsrf/reterInss) sem linha em fiscal.retencao_config (nem
    // do tenant, nem nacional): o motor devolve 400 em vez de deixar de reter calado.
    public static final String FISCAL_TRIBUTO_SEM_ALIQUOTA_RETENCAO = "FISCAL_TRIBUTO_SEM_ALIQUOTA_RETENCAO";

    // fiscal.aliquota_regime_tributo (item 7.7): override por regime que o percentual único de
    // regime_dif_ncm/regime_cclasstrib não expressa — redução isolada por tributo (Prouni, art.
    // 308, zera só CBS) ou alíquota somada em valor ABSOLUTO (serviço financeiro, art. 233).
    // Distintos de TRIBUTO_IRRF/CSRF/INSS acima, que são de retenção, não do cálculo de saída.
    public static final String FISCAL_TRIBUTO_IBS = "IBS";
    public static final String FISCAL_TRIBUTO_CBS = "CBS";
    public static final String FISCAL_TRIBUTO_TOTAL = "TOTAL";
    public static final String FISCAL_TIPO_PERCENTUAL_REDUCAO = "PERCENTUAL_REDUCAO";
    public static final String FISCAL_TIPO_ALIQUOTA_ABSOLUTA = "ALIQUOTA_ABSOLUTA";

    // Art. 57 §7º da LC 214/2025 (incluído pela LC 227/2026) — revenda de bem que não gerou
    // crédito na entrada (uso e consumo pessoal) pode excluir da base de saída o valor de
    // aquisição, até o limite do valor da venda. Só existe do lado da SAÍDA — a vedação em si
    // já é decidida na entrada (item 4), então declarar o flag numa entrada não faz sentido.
    public static final String FISCAL_VEDACAO_57_APENAS_SAIDA = "FISCAL_VEDACAO_57_APENAS_SAIDA";
    // Flag ligada sem o valor de aquisição: sem ele não dá pra calcular a exclusão — 400 em vez
    // de tratar como zero (o que devolveria o mesmo imposto de uma venda comum, calado).
    public static final String FISCAL_VEDACAO_57_SEM_VALOR_AQUISICAO = "FISCAL_VEDACAO_57_SEM_VALOR_AQUISICAO";
    // Memória de cálculo da exclusão (art. 57 §7º). Placeholders: valor excluído, valor de aquisição.
    public static final String FISCAL_MEMORIA_VEDACAO_57 =
            "Art. 57 §7º LC 214/2025: exclusão de %s da base de cálculo (bem sem crédito na "
                    + "entrada, valor de aquisição %s)";

    // Etapa 0 do contrato XML-ready (spec/modulos/emissao-fiscal/emissao-fiscal.md §10) — modBC da
    // NF-e sempre "3" (Valor da Operação): fiscal.matriz_tributaria (fiscal-schema-011) só modela
    // alíquota nominal + redução de base, nunca pauta fiscal (modBC 1) ou preço tabelado (modBC 2).
    public static final String FISCAL_ICMS_MODBC_VALOR_OPERACAO = "3";

    // Etapa 0 — resolução de CST-ICMS/CSOSN e CFOP real (spec/modulos/emissao-fiscal/emissao-fiscal.md
    // §11, revisão 22/09/2026). fiscal.cst_icms_regra agrupa o regime do emitente em dois baldes —
    // CST (regime normal) e CSOSN (Simples Nacional, inclusive excesso de sublimite) — cruzados com a
    // situação derivada de RegimeDiferenciado (aliquotaZero/reducaoPercentual). ST/pauta/DIFAL
    // seguem fora de escopo (spec/fiscal/motor-fiscal-proximos-passos.md linha 163) — sem linha
    // nessas situações o motor não inventa código, cstIcms/csosn saem null.
    public static final String FISCAL_CST_GRUPO_NORMAL = "NORMAL";
    public static final String FISCAL_CST_GRUPO_SIMPLES = "SIMPLES";
    public static final String FISCAL_CST_SITUACAO_INTEGRAL = "INTEGRAL";
    public static final String FISCAL_CST_SITUACAO_REDUZIDA = "REDUZIDA";
    public static final String FISCAL_CST_SITUACAO_ISENTA = "ISENTA";

    // fiscal.cfop_regra resolve o CFOP real quando o chamador declara a natureza da operação em vez
    // de um código pronto. Âmbito deriva de ufOrigem x ufDestino; exterior fica de fora por falta de
    // sinal de país no request (gap documentado na spec). Só VENDA tem consumidor real hoje
    // (FiscalServiceClient) — as demais foram semeadas a partir da tabela oficial de CFOP
    // (spec/tabela_cfop.pdf) pra já existirem quando um fluxo real de devolução/transferência/
    // remessa precisar (P2P, Estoque); nenhum código Java as chama ainda.
    public static final String NATUREZA_OPERACAO_VENDA = "VENDA";
    public static final String NATUREZA_OPERACAO_DEVOLUCAO_COMPRA = "DEVOLUCAO_COMPRA";
    public static final String NATUREZA_OPERACAO_TRANSFERENCIA = "TRANSFERENCIA";
    public static final String NATUREZA_OPERACAO_REMESSA_BONIFICACAO = "REMESSA_BONIFICACAO";
    public static final String NATUREZA_OPERACAO_REMESSA_AMOSTRA = "REMESSA_AMOSTRA";
    public static final String FISCAL_CFOP_AMBITO_INTERNO = "INTERNO";
    public static final String FISCAL_CFOP_AMBITO_INTERESTADUAL = "INTERESTADUAL";
    // cfop ausente e sem naturezaOperacao para resolver — nada a calcular no escuro.
    public static final String FISCAL_NATUREZA_OPERACAO_OBRIGATORIA = "FISCAL_NATUREZA_OPERACAO_OBRIGATORIA";
    // Resolução de CFOP por natureza/UF exige as duas UFs, igual à transição legado (fatia 3c).
    public static final String FISCAL_UF_OBRIGATORIA_RESOLUCAO_CFOP = "FISCAL_UF_OBRIGATORIA_RESOLUCAO_CFOP";
    // naturezaOperacao/âmbito sem linha em fiscal.cfop_regra — 400 em vez de chutar um CFOP.
    public static final String FISCAL_CFOP_REGRA_NAO_ENCONTRADA = "FISCAL_CFOP_REGRA_NAO_ENCONTRADA";

    // O2C — Pedido de venda (operacoes-service, schema vendas — spec/modulos/o2c-vendas/o2c-vendas.md §4/§7/§8, Fase 3)
    public static final String PEDIDO = "PEDIDO";
    public static final String PEDIDO_NOT_FOUND = "Pedido não encontrado!";
    public static final String PEDIDO_SEM_FALHA_DE_ENVIO = "O pedido não tem nota com falha de envio para reenviar.";
    public static final String PEDIDO_SEM_ITENS = "Pedido deve ter ao menos um item";
    public static final String PEDIDO_ITEM_QUANTIDADE_INVALIDA = "Quantidade do item deve ser maior que zero";
    public static final String PEDIDO_ITEM_DESCONTO_INVALIDO =
            "Desconto do item deve ser maior ou igual a zero e menor que o valor bruto do item";
    // Placeholder: produtoId duplicado.
    public static final String PEDIDO_ITEM_PRODUTO_DUPLICADO = "Produto duplicado no pedido: %s";
    // Placeholder: produtoId sem preço. Item sem precoUnitario informado cai aqui quando o motor de
    // preço (spec/modulos/precos/motor-resolucao-preco.md) não resolve preço em nenhum nível da cascata.
    public static final String PEDIDO_ITEM_SEM_PRECO =
            "Produto %s não possui preço vigente; informe o preço manualmente.";
    public static final String PEDIDO_DATA_VALIDADE_INVALIDA =
            "Data de validade não pode ser anterior à data de emissão";
    // Placeholders: status atual, status de destino.
    public static final String PEDIDO_TRANSICAO_INVALIDA = "Transição inválida: pedido em %s não pode ir para %s";
    public static final String PEDIDO_CONDICAO_PAGAMENTO_OBRIGATORIA =
            "Condição de pagamento é obrigatória para confirmar o pedido";
    // Placeholder: data de validade expirada.
    public static final String PEDIDO_ORCAMENTO_EXPIRADO = "Orçamento expirado — data de validade %s já passou";
    // Placeholders: exposição calculada, limite de crédito. Motivo gravado no pedido_status_historico.
    public static final String PEDIDO_BLOQUEADO_CREDITO_MOTIVO =
            "Limite de crédito excedido: exposição de %s supera o limite de %s";
    public static final String PEDIDO_CONFIRMADO_COM_BYPASS_MOTIVO =
            "Confirmado com estouro de limite de crédito (exposição %s > limite %s) por usuário com "
                    + "permissão de bypass";
    public static final String PEDIDO_DEPOSITO_OBRIGATORIO = "Depósito é obrigatório para expedir o pedido";
    public static final String PEDIDO_TRANSPORTADORA_OBRIGATORIA =
            "Transportadora é obrigatória quando a modalidade de frete não é SEM_FRETE";
    public static final String PEDIDO_MOTIVO_CANCELAMENTO_OBRIGATORIO = "Motivo do cancelamento é obrigatório";
    // Placeholder: soma dos percentuais encontrada.
    public static final String PEDIDO_PARCELAS_PERCENTUAL_INVALIDO =
            "Soma dos percentuais das parcelas da condição de pagamento deve ser 100 (atual: %s)";
    // Placeholder: tenantId.
    public static final String PEDIDO_NUMERACAO_FALHA = "Falha ao obter numeração do pedido para o tenant %s";
    // O2C — Fase 4 (API/controllers, spec/modulos/o2c-vendas/o2c-vendas.md §5/§10)
    public static final String PEDIDO_UPDATE_SO_ORCAMENTO = "Só é possível editar pedido em status ORCAMENTO";
    public static final String PEDIDO_RECALCULO_SO_ORCAMENTO =
            "Só é possível recalcular preços de pedido em status ORCAMENTO";

    // O2C — Suporte a serviço no item do pedido (spec/modulos/o2c-vendas/o2c-vendas.md, Rev. 8)
    public static final String PEDIDO_EXPEDICAO_SO_MERCADORIA =
            "Pedido só com serviços não passa por expedição; fature diretamente";
    // Placeholder: produtoId.
    public static final String PEDIDO_PRODUTO_NAO_ENCONTRADO = "Produto não encontrado: %s";
    // Placeholder: nome do produto.
    public static final String PEDIDO_PRODUTO_INATIVO = "Produto inativo: %s";
    public static final String PEDIDO_CLIENTE_INATIVO = "Cliente inativo";
    // Referências opcionais do pedido (spec o2c-vendas §7). Placeholder: rótulo abaixo.
    public static final String PEDIDO_REFERENCIA_INVALIDA = "%s: cadastro inexistente ou inativo";
    public static final String REFERENCIA_VENDEDOR = "Vendedor";
    public static final String REFERENCIA_CONDICAO_PAGAMENTO = "Condição de pagamento";
    public static final String REFERENCIA_TRANSPORTADORA = "Transportadora";
    public static final String REFERENCIA_DEPOSITO = "Depósito";
    // Placeholder: nome do produto.
    public static final String PEDIDO_SERVICO_SEM_CODIGO = "Serviço sem código de serviço no cadastro: %s";
    // Placeholder: produtoId. Defesa: tipoItem só fica null se o controller não tiver resolvido
    // o produto antes de montar a entidade — não deveria acontecer no fluxo normal via API.
    public static final String PEDIDO_ITEM_SEM_TIPO = "Tipo do item não resolvido para o produto %s";
    public static final String CADASTRO_SERVICE_INDISPONIVEL = "Serviço de cadastros indisponível";

    // O2C — D4: integração fiscal no faturamento (spec/modulos/o2c-vendas/o2c-vendas.md §8, Rev. 8)
    public static final String FISCAL_SERVICE_INDISPONIVEL = "Serviço fiscal indisponível, tente novamente";
    // Placeholders: produtoId, motivo devolvido pelo fiscal-service (ex.: FISCAL_CCLASSTRIB_OBRIGATORIO).
    public static final String PEDIDO_FISCAL_CALCULO_REJEITADO = "Cálculo fiscal rejeitado para o produto %s: %s";
    // Códigos do motor fiscal que chegam ao usuário no faturamento, traduzidos (PT-BR). Código fora
    // desta lista é mostrado como veio.
    public static final java.util.Map<String, String> FISCAL_MENSAGENS_AMIGAVEIS = java.util.Map.ofEntries(
            java.util.Map.entry(FISCAL_CCLASSTRIB_OBRIGATORIO,
                    "informe a classificação tributária (cClassTrib) no cadastro do serviço."),
            java.util.Map.entry(FISCAL_CCLASSTRIB_INVALIDO_PARA_SERVICO,
                    "o cClassTrib informado não vale para o Código do Serviço (item da LC 116, ex.: 01.06). Confira os dois no cadastro do produto."),
            java.util.Map.entry(FISCAL_NCM_OU_SERVICO_OBRIGATORIO,
                    "o produto precisa de NCM (mercadoria) ou Código do Serviço (serviço)."),
            java.util.Map.entry(FISCAL_NCM_E_SERVICO_CONFLITANTES,
                    "o produto tem NCM e Código do Serviço ao mesmo tempo. Deixe só um."),
            java.util.Map.entry(FISCAL_NCM_NAO_ENCONTRADO,
                    "o NCM do produto não existe na tabela fiscal."),
            java.util.Map.entry(FISCAL_ISS_SEM_COBERTURA,
                    "não há alíquota de ISS cadastrada para o município e o serviço."),
            java.util.Map.entry(FISCAL_ICMS_SEM_COBERTURA,
                    "não há alíquota de ICMS cadastrada para as UFs da operação."),
            java.util.Map.entry(FISCAL_VIGENCIA_SEM_COBERTURA,
                    "não há tabela fiscal vigente para a data da operação."),
            java.util.Map.entry(FISCAL_UF_OBRIGATORIA_TRANSICAO,
                    "falta a UF do cliente. Confira o endereço dele."));
    public static final String PEDIDO_FISCAL_CALCULO_REJEITADO_SEM_DETALHE =
            "confira a classificação tributária (cClassTrib), o NCM ou código do serviço do produto e o endereço do cliente.";
    // Default do request ao fiscal-service para serviço — NFS-e não tem CFOP no XML, o valor só é
    // sinal interno de SAÍDA para o motor (mercadoria resolve o CFOP real via fiscal.cfop_regra,
    // Etapa 0 — ver ponytail em FiscalServiceClient). Regime tributário do emitente ainda não é
    // campo modelado no pedido (ver ponytail em FiscalServiceClient).
    public static final String PEDIDO_FISCAL_CFOP_SERVICO_DEFAULT = "5933";

    // O2C — Fase 5: eventos Kafka das transições de pedido (spec/modulos/o2c-vendas/o2c-vendas.md §8)
    public static final String PEDIDO_CONFIRMADO_TOPIC = "venda.pedido.confirmado";
    public static final String PEDIDO_FATURADO_TOPIC = "venda.pedido.faturado";
    public static final String PEDIDO_CANCELADO_TOPIC = "venda.pedido.cancelado";
    public static final String AUDIT_ACAO_PEDIDO_CONFIRMADO = "PEDIDO_CONFIRMADO";
    public static final String AUDIT_ACAO_PEDIDO_FATURADO = "PEDIDO_FATURADO";
    public static final String AUDIT_ACAO_PEDIDO_CANCELADO = "PEDIDO_CANCELADO";
    public static final String AUDIT_ACAO_PEDIDO_SNAPSHOT_FISCAL_RECALCULADO = "PEDIDO_SNAPSHOT_FISCAL_RECALCULADO";
    public static final String AUDIT_ACAO_PEDIDO_NOTA_REENVIADA = "PEDIDO_NOTA_REENVIADA";
    /** Motivo gravado na versão 2+ do snapshot fiscal criada no reenvio (%s = data da competência). */
    public static final String FISCAL_MOTIVO_RECALCULO_PIS_COFINS =
            "Recálculo no reenvio: snapshot anterior sem PIS/COFINS; competência %s";

    // Estoque — saldo e movimento (operacoes-service, schema estoque — spec/modulos/estoque/estoque.md §4/§6, Fase E3)
    public static final String ESTOQUE_DEPOSITO_OBRIGATORIO =
            "Depósito é obrigatório para registrar movimento de estoque";
    public static final String ESTOQUE_SEM_LINHAS = "Movimento de estoque deve ter ao menos uma linha";
    public static final String ESTOQUE_QUANTIDADE_INVALIDA = "Quantidade do movimento deve ser maior que zero";
    // [superado por ESTOQUE_TIPO_AJUSTE_OBRIGATORIO, RN-EST-11/D9, §12] motivo virou opcional.
    public static final String ESTOQUE_MOTIVO_TAMANHO_INVALIDO = "Motivo deve ter no máximo 500 caracteres";
    public static final String ESTOQUE_ORIGEM_ID_OBRIGATORIO =
            "Documento de origem é obrigatório para este tipo de movimento";
    // Placeholders: produtoId, depositoId, saldo atual, origemId do documento (RN-EST-05).
    public static final String ESTOQUE_SALDO_INSUFICIENTE =
            "Saldo insuficiente do produto %s no depósito %s (saldo atual: %s) para o documento %s";
    // RN-EST-07: violação do índice único parcial (mesmo documento já gerou este movimento).
    public static final String ESTOQUE_MOVIMENTO_DUPLICADO =
            "Este documento já teve este movimento de estoque registrado";
    public static final String ESTOQUE_QUANTIDADE_CONTADA_INVALIDA =
            "Quantidade contada não pode ser negativa";
    public static final String ESTOQUE_ORIGEM_AJUSTE_INVALIDA =
            "Origem do ajuste deve ser AJUSTE ou INVENTARIO";
    // RN-EST-10 [D7, §12] — sem centro de custo não há contrapartida contábil (D Despesa / C Estoque).
    public static final String ESTOQUE_CENTRO_CUSTO_OBRIGATORIO =
            "Centro de custo é obrigatório para consumo interno (requisição de almoxarifado)";
    // RN-EST-11 [D9, §12] — substitui motivo livre como campo obrigatório de ajuste/inventário.
    public static final String ESTOQUE_TIPO_AJUSTE_OBRIGATORIO =
            "Tipo de ajuste é obrigatório para ajuste ou inventário";
    // RN-EST-11 [D9, §12] — ajuste positivo sem lastro de valor não entra (exceto carga de saldo inicial).
    public static final String ESTOQUE_AJUSTE_ENTRADA_SEM_CUSTO =
            "Ajuste de entrada exige custo informado, exceto para SALDO_INICIAL";
    // RN-EST-12 [D10, §12] — bloqueio de saldo negativo por finalidade do produto, substitui a flag
    // única estoque.bloquear-saida (REVENDA/USO_CONSUMO/MATERIA_PRIMA sem override reaproveita
    // ESTOQUE_SALDO_INSUFICIENTE; PRODUTO_ACABADO nunca bloqueia).
    public static final String ESTOQUE_PENDENCIA_NOT_FOUND = "Pendência de estoque não encontrada";
    public static final String ESTOQUE_PENDENCIA_JA_RESOLVIDA = "Pendência de estoque já foi resolvida";
    // RN-EST-13 [D10, §12] — fechamento de período não fecha com pendência aberta ou saldo negativo.
    public static final String ESTOQUE_FECHAMENTO_COMPETENCIA_INVALIDA = "Competência deve estar no formato aaaa-mm";
    public static final String ESTOQUE_FECHAMENTO_JA_REALIZADO = "Esta competência já foi fechada";
    public static final String ESTOQUE_FECHAMENTO_PENDENCIA_ABERTA =
            "Existem pendências de estoque não resolvidas — fechamento bloqueado";
    public static final String ESTOQUE_FECHAMENTO_SALDO_NEGATIVO =
            "Existem saldos de estoque negativos — fechamento bloqueado";
    // RN-EST-13: período fechado trava novo movimento com data dentro da competência já fechada.
    public static final String ESTOQUE_PERIODO_FECHADO =
            "Período de estoque já fechado para esta competência — reabra o fechamento para lançar movimentos retroativos";

    // Produção própria (Fase 2, D11, §12) — ficha técnica + ordem de produção.
    public static final String PRODUCAO_FICHA_TECNICA_SEM_ITENS = "Ficha técnica deve ter ao menos um componente";
    public static final String PRODUCAO_FICHA_TECNICA_PRODUTO_PROPRIO_COMPONENTE =
            "Produto acabado não pode ser componente da própria ficha técnica";
    public static final String PRODUCAO_FICHA_TECNICA_INEXISTENTE_PARA_PRODUTO =
            "Não existe ficha técnica ativa para este produto acabado";
    public static final String PRODUCAO_ORDEM_NOT_FOUND = "Ordem de produção não encontrada";
    public static final String PRODUCAO_ORDEM_STATUS_INVALIDO = "Ordem de produção não está aberta";
    public static final String PRODUCAO_QUANTIDADE_PRODUZIDA_INVALIDA = "Quantidade produzida deve ser maior que zero";

    // P2P — Requisição de compra (operacoes-service, schema compras — spec/p2p-compras.md, Fase 1b)
    public static final String REQUISICAO_COMPRA_NOT_FOUND = "Requisição de compra não encontrada";
    // Placeholders: status atual, status destino (RN-P2P-09).
    public static final String REQUISICAO_COMPRA_TRANSICAO_INVALIDA =
            "Transição de status inválida: %s -> %s";
    public static final String REQUISICAO_COMPRA_SEM_ITENS =
            "Requisição de compra deve ter ao menos um item";
    public static final String REQUISICAO_COMPRA_UPDATE_SO_RASCUNHO =
            "Requisição de compra só pode ser editada enquanto estiver em RASCUNHO";
    public static final String REQUISICAO_COMPRA_DEPOSITO_OBRIGATORIO =
            "Depósito é obrigatório quando a requisição tem item de mercadoria";
    public static final String REQUISICAO_COMPRA_MOTIVO_REPROVACAO_OBRIGATORIO =
            "Motivo é obrigatório para reprovar a requisição";
    public static final String REQUISICAO_COMPRA_MOTIVO_CANCELAMENTO_OBRIGATORIO =
            "Motivo é obrigatório para cancelar a requisição";
    // Placeholder: tenantId.
    public static final String REQUISICAO_COMPRA_NUMERACAO_FALHA =
            "Falha ao gerar numeração de requisição de compra para o tenant %s";
    // RN-P2P-10: dataNecessidade não pode ser anterior a hoje na criação.
    public static final String REQUISICAO_COMPRA_DATA_NECESSIDADE_INVALIDA =
            "Data de necessidade não pode ser anterior a hoje";

    // P2P — Pedido de compra (operacoes-service, schema compras — spec/p2p-compras.md, Fase 2)
    public static final String PEDIDO_COMPRA_NOT_FOUND = "Pedido de compra não encontrado";
    // Placeholders: status atual, status destino (RN-P2P-09).
    public static final String PEDIDO_COMPRA_TRANSICAO_INVALIDA =
            "Transição de status inválida: %s -> %s";
    public static final String PEDIDO_COMPRA_SEM_ITENS =
            "Pedido de compra deve ter ao menos um item";
    public static final String PEDIDO_COMPRA_UPDATE_SO_RASCUNHO =
            "Pedido de compra só pode ser editado enquanto estiver em RASCUNHO";
    // RN-P2P-02: fornecedor precisa estar ativo na emissão. Placeholder: nome do fornecedor.
    public static final String PEDIDO_COMPRA_FORNECEDOR_INATIVO =
            "Fornecedor %s está inativo e não pode receber pedidos de compra";
    // RN-P2P-03: condição de pagamento é obrigatória.
    public static final String PEDIDO_COMPRA_CONDICAO_PAGAMENTO_OBRIGATORIA =
            "Condição de pagamento é obrigatória para o pedido de compra";
    public static final String PEDIDO_COMPRA_MOTIVO_REPROVACAO_OBRIGATORIO =
            "Motivo é obrigatório para reprovar o pedido de compra";
    public static final String PEDIDO_COMPRA_MOTIVO_CANCELAMENTO_OBRIGATORIO =
            "Motivo é obrigatório para cancelar o pedido de compra";
    public static final String PEDIDO_COMPRA_MOTIVO_ENCERRAMENTO_OBRIGATORIO =
            "Motivo é obrigatório para encerrar o saldo do pedido de compra";
    // Placeholder: tenantId.
    public static final String PEDIDO_COMPRA_NUMERACAO_FALHA =
            "Falha ao gerar numeração de pedido de compra para o tenant %s";
    // RN-P2P-10: datas não podem ser anteriores a hoje.
    public static final String PEDIDO_COMPRA_DATA_PREVISAO_INVALIDA =
            "Data de previsão de entrega não pode ser anterior a hoje";
    // RN-P2P-04: alerta (não bloqueia) quando preco_unitario > preco_custo × tolerância.
    public static final BigDecimal PEDIDO_COMPRA_TOLERANCIA_PRECO_ALERTA = new BigDecimal("1.30");

    // P2P — Cotação multi-fornecedor (operacoes-service, schema compras — spec/p2p-compras.md, Fase 5)
    public static final String COTACAO_COMPRA_NOT_FOUND = "Cotação de compra não encontrada";
    public static final String COTACAO_COMPRA_FORNECEDOR_NOT_FOUND = "Fornecedor não convidado nesta cotação";
    // Placeholders: status atual, status destino (RN-P2P-09).
    public static final String COTACAO_COMPRA_TRANSICAO_INVALIDA =
            "Transição de status inválida: %s -> %s";
    public static final String COTACAO_COMPRA_SEM_ITENS =
            "Cotação de compra deve ter ao menos um item";
    public static final String COTACAO_COMPRA_SEM_FORNECEDORES =
            "Cotação de compra deve ter ao menos um fornecedor convidado";
    // RN-P2P-02: fornecedor precisa estar ativo no convite. Placeholder: nome do fornecedor.
    public static final String COTACAO_COMPRA_FORNECEDOR_INATIVO =
            "Fornecedor %s está inativo e não pode ser convidado para cotação";
    // RN-P2P-03: condição de pagamento é obrigatória na resposta do fornecedor.
    public static final String COTACAO_COMPRA_CONDICAO_PAGAMENTO_OBRIGATORIA =
            "Condição de pagamento é obrigatória na resposta da cotação";
    public static final String COTACAO_COMPRA_RESPOSTA_ITENS_INCOMPLETA =
            "A resposta deve informar o preço de todos os itens da cotação";
    public static final String COTACAO_COMPRA_VENCEDOR_OBRIGATORIO =
            "É obrigatório selecionar o fornecedor vencedor para encerrar a cotação";
    public static final String COTACAO_COMPRA_MOTIVO_CANCELAMENTO_OBRIGATORIO =
            "Motivo é obrigatório para cancelar a cotação";
    // Placeholder: tenantId.
    public static final String COTACAO_COMPRA_NUMERACAO_FALHA =
            "Falha ao gerar numeração de cotação de compra para o tenant %s";

    // P2P — Recebimento de mercadoria (operacoes-service, spec/p2p-compras.md, Fase 3)
    public static final String RECEBIMENTO_COMPRA_NOT_FOUND = "Recebimento de mercadoria não encontrado";
    // Placeholders: status atual, status destino (RN-P2P-09).
    public static final String RECEBIMENTO_COMPRA_TRANSICAO_INVALIDA = "Transição de status inválida: %s -> %s";
    public static final String RECEBIMENTO_COMPRA_SEM_ITENS = "Recebimento de mercadoria deve ter ao menos um item";
    public static final String RECEBIMENTO_COMPRA_UPDATE_SO_EM_CONFERENCIA =
            "Recebimento de mercadoria só pode ser editado enquanto estiver em EM_CONFERENCIA";
    public static final String RECEBIMENTO_COMPRA_PEDIDO_STATUS_INVALIDO =
            "Só é possível registrar recebimento para pedido ENVIADO ou RECEBIDO_PARCIAL";
    public static final String RECEBIMENTO_COMPRA_ITEM_PEDIDO_INVALIDO =
            "Item do pedido informado não pertence a este pedido de compra";
    // Obrigatório só se houver item de mercadoria no recebimento (Rev. 5).
    public static final String RECEBIMENTO_COMPRA_DEPOSITO_OBRIGATORIO =
            "Depósito é obrigatório quando o recebimento tem item de mercadoria";
    // RN-P2P-05: quantidade recebida (acumulada) não pode exceder o pedido em mais de 5%.
    // Placeholders: produtoId, quantidade acumulada tentada, limite (pedido x tolerância).
    public static final String RECEBIMENTO_COMPRA_QUANTIDADE_EXCEDE_TOLERANCIA =
            "Quantidade recebida do produto %s excede a tolerância permitida (%s > limite de %s)";
    // RN-P2P-11: item cujo Produto.tipo = SERVICO exige Produto.codigoServico preenchido.
    public static final String RECEBIMENTO_COMPRA_ITEM_SERVICO_SEM_CODIGO =
            "Produto %s é um serviço e precisa ter código de serviço cadastrado para ser recebido";
    // RN-P2P-07: nfeSerie/nfeChave obrigatórios se NFE; nfseCodigoVerificacao obrigatório se NFSE.
    public static final String RECEBIMENTO_COMPRA_DADOS_FISCAIS_INCONSISTENTES =
            "Dados fiscais inconsistentes com o tipo de documento informado (%s)";
    // Placeholder: tenantId.
    public static final String RECEBIMENTO_COMPRA_NUMERACAO_FALHA =
            "Falha ao gerar numeração de recebimento de mercadoria para o tenant %s";
    // RN-P2P-05: tolerância de +5% sobre a quantidade pedida (decisão do usuário).
    public static final BigDecimal RECEBIMENTO_COMPRA_TOLERANCIA_QUANTIDADE = new BigDecimal("1.05");

    // Tópicos Kafka do recebimento (spec/p2p-compras.md §"Integração com estoque", Fase 3) —
    // só notificação externa (BI, ultimo_preco_compra); a baixa de estoque em si é in-process.
    public static final String RECEBIMENTO_CONFIRMADO_TOPIC = "compra.recebimento.confirmado";
    public static final String RECEBIMENTO_CANCELADO_TOPIC = "compra.recebimento.cancelado";
    public static final String RECEBIMENTO_COMPRA = "RECEBIMENTO_COMPRA";
    public static final String AUDIT_ACAO_RECEBIMENTO_CONFIRMADO = "RECEBIMENTO_CONFIRMADO";
    public static final String AUDIT_ACAO_RECEBIMENTO_CANCELADO = "RECEBIMENTO_CANCELADO";

    // P2P — Faturamento do recebimento (operacoes-service, spec/p2p-compras.md, Fase 4)
    // RN-P2P-06: soma dos percentuais das parcelas da condição de pagamento deve ser 100%.
    // Placeholder: soma encontrada.
    public static final String RECEBIMENTO_COMPRA_PARCELAS_PERCENTUAL_INVALIDO =
            "Soma dos percentuais das parcelas deve ser 100 (atual: %s)";
    // Publica nfe.entrada.aprovada (Fin.md §F4.2) pro financeiro-service gerar os títulos pagar —
    // publicado desde já, sem consumidor (decisão do usuário, ver spec/p2p-compras.md).
    public static final String NFE_ENTRADA_APROVADA_TOPIC = "nfe.entrada.aprovada";
    public static final String AUDIT_ACAO_RECEBIMENTO_FATURADO = "RECEBIMENTO_FATURADO";

    // Migração de dados (migracao-service, spec/onboarding-pagamento/{exportacao,migracao}-dados-syax.md)
    // Vocabulário de entity_type com destino no MVP (mesmo do seed de canonical_schema_field).
    public static final String MIGRACAO_ENTIDADE_CLIENTE = "CUSTOMER";
    public static final String MIGRACAO_ENTIDADE_PRODUTO = "PRODUCT";
    public static final String MIGRACAO_SCHEMA_VERSION_ATUAL = "1.0";

    // Permissões (seed em migracao-schema-002.yaml)
    public static final String MIGRACAO_DOMINIO_PERMISSAO = "MIGRACAO";
    public static final String MIGRACAO_AUTH_EXPORTAR = "MIGRACAO_EXPORTAR";
    public static final String MIGRACAO_AUTH_IMPORTAR = "MIGRACAO_IMPORTAR";

    // Export — estados do batch (spec exportacao-dados-syax.md §6)
    public static final String EXPORT_STATUS_REQUESTED = "REQUESTED";
    public static final String EXPORT_STATUS_PROCESSING = "PROCESSING";
    public static final String EXPORT_STATUS_READY = "READY";
    public static final String EXPORT_STATUS_DOWNLOADED = "DOWNLOADED";
    public static final String EXPORT_STATUS_EXPIRED = "EXPIRED";
    public static final String EXPORT_STATUS_FAILED = "FAILED";

    public static final String EXPORT_FORMATO_XLSX = "XLSX";
    public static final String EXPORT_FORMATO_CSV = "CSV";

    // Export — ações do export_audit_log
    public static final String EXPORT_AUDIT_REQUESTED = "REQUESTED";
    public static final String EXPORT_AUDIT_GENERATED = "GENERATED";
    public static final String EXPORT_AUDIT_DOWNLOADED = "DOWNLOADED";
    public static final String EXPORT_AUDIT_DOWNLOAD_DENIED = "DOWNLOAD_DENIED";
    public static final String EXPORT_AUDIT_EXPIRED = "EXPIRED";

    public static final String EXPORT_MOTIVO_CANCELAMENTO = "CANCELLATION";
    public static final Set<String> EXPORT_MOTIVOS = Set.of("ROUTINE_BACKUP", "CANCELLATION", "AUDIT", "OTHER");

    // Export — catálogo DESCOBERTO do information_schema dentro destes schemas (tabela nova com
    // tenant_id entra sozinha, sem mexer em código) menos a lista de exclusão abaixo.
    public static final List<String> EXPORT_SCHEMAS = List.of("cadastros", "compras", "emissao", "estoque", "vendas");
    // schema.tabela que NUNCA exportam: certificado_digital guarda a chave privada do e-CNPJ A1;
    // configuracao_nfse/credenciamento_sefaz podem guardar credencial; o resto é técnico.
    public static final Set<String> EXPORT_TABELAS_EXCLUIDAS = Set.of(
            "emissao.certificado_digital", "emissao.idempotency_key", "emissao.outbox_evento",
            "emissao.configuracao_nfse", "emissao.credenciamento_sefaz",
            "emissao.parametro_plataforma");
    // Primeira que existir na tabela vira o filtro de período; nenhuma = tabela sempre completa.
    public static final List<String> EXPORT_COLUNAS_DATA = List.of("created_at", "ocorrido_em", "criada_em", "data_fechamento");
    public static final String EXPORT_COLUNA_TENANT = "tenant_id";
    /** Trechos de nome de coluna que sugerem segredo (senha, token, credencial): tabela exportada com uma delas gera WARN + métrica para revisão. */
    public static final List<String> EXPORT_COLUNAS_SENSIVEIS = List.of("senha", "secret", "token", "csc", "password", "credencial", "chave_privada");
    public static final String EXPORT_METRICA_COLUNA_SENSIVEL = "export_catalogo_coluna_sensivel_total";
    public static final int EXPORT_FETCH_SIZE = 1000;
    // Teto do formato XLSX por aba (1.048.576 menos o cabeçalho).
    public static final int EXPORT_XLSX_MAX_LINHAS = 1_048_575;
    public static final int EXPORT_MAX_TENTATIVAS = 3;
    // Resultado de uma execução de extração (tag "resultado" das métricas) e nomes das métricas do export.
    public static final String EXPORT_RESULTADO_PRONTO = "pronto";
    public static final String EXPORT_RESULTADO_FALHA = "falha";
    public static final String EXPORT_RESULTADO_RETRY = "retry";
    public static final String EXPORT_RESULTADO_PERDIDO = "perdido";
    public static final String EXPORT_METRICA_EXECUCOES = "export_execucoes_total";
    public static final String EXPORT_METRICA_DURACAO = "export_duracao_segundos";
    public static final String EXPORT_METRICA_MANUTENCAO = "export_manutencao_total";
    public static final String EXPORT_METRICA_EMAIL = "export_email_total";
    public static final String EXPORT_EMAIL_RESULTADO_PUBLICADO = "publicado";
    // Textos do e-mail do export (renderizados pelo auth-service).
    public static final String EXPORT_EMAIL_ASSUNTO_PRONTO = "Sua exportação de dados está pronta";
    public static final String EXPORT_EMAIL_TITULO_PRONTO = "Sua exportação de dados está pronta para download.";
    public static final String EXPORT_EMAIL_ASSUNTO_EXPIRA = "Sua exportação de dados expira em breve";
    public static final String EXPORT_EMAIL_TITULO_EXPIRA = "Sua exportação de dados expira em menos de 24 horas e ainda não foi baixada.";
    public static final String EXPORT_EMAIL_BOTAO_POSSE = "Baixar meus dados";
    public static final String EXPORT_EMAIL_BOTAO_TELA = "Abrir Exportar Dados";
    public static final String EXPORT_TELA_CAMINHO = "/web/dados/exportar";
    public static final String IMPORT_METRICA_MANUTENCAO = "import_manutencao_total";
    /** Spec export §7: pedido → READY acima disso é degradação (alerta interno). */
    public static final int EXPORT_SLA_PRONTO_MINUTOS = 15;
    public static final String EXPORT_METRICA_PRONTO_APOS_PEDIDO = "export_pronto_apos_pedido_segundos";
    public static final String EXPORT_METRICA_ALERTA = "export_alerta_total";
    public static final String EXPORT_ALERTA_TIPO_LENTO = "lento";
    public static final String EXPORT_ALERTA_TIPO_FALHA_DEFINITIVA = "falha_definitiva";
    public static final String EXPORT_ALERTA_LENTO = "ALERTA export: {} do tenant {} levou {} min do pedido até ficar pronto (limite {} min)";
    public static final String EXPORT_ALERTA_FALHA_DEFINITIVA = "ALERTA export: {} do tenant {} falhou de vez na tentativa {} ({})";
    /** Spec export §10: export de cancelamento é sinal de churn, o CS entra em contato (o export em si nunca é atrasado). */
    public static final String EXPORT_ALERTA_CANCELAMENTO = "ALERTA CS: tenant {} pediu um export de cancelamento ({}); entrar em contato para entender o motivo";

    public static final String EXPORT_GRUPO_EMISSAO_ROTULO = "Emissão Fiscal";

    public static final String EXPORT_ESCOPO_VAZIO = "Selecione ao menos uma tabela para exportar";
    public static final String EXPORT_TABELA_INDISPONIVEL = "Tabela não disponível para exportação: %s";
    public static final String EXPORT_PERIODO_INVALIDO = "A data final não pode ser anterior à data inicial";
    public static final String EXPORT_FORMATO_INVALIDO = "Formato inválido. Use XLSX ou CSV";
    public static final String EXPORT_MOTIVO_INVALIDO = "Motivo inválido";
    public static final String EXPORT_NAO_ENCONTRADO = "Exportação não encontrada";
    public static final String EXPORT_FALHA_GERACAO = "Não foi possível gerar a exportação";
    public static final String EXPORT_XLSX_LIMITE_EXCEDIDO = "A tabela %s excede o limite do XLSX; solicite a exportação em CSV";

    // Download (fatia 2)
    public static final String EXPORT_EXPIRADA = "Esta exportação expirou. Solicite uma nova exportação";
    public static final String EXPORT_ARQUIVO_INDISPONIVEL = "Os arquivos desta exportação não estão mais disponíveis. Solicite uma nova exportação";
    public static final String EXPORT_CONTENT_TYPE_XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
    public static final String EXPORT_CONTENT_TYPE_ZIP = "application/zip";

    // Suporte (admin da plataforma): vê metadados dos exports de qualquer tenant, nunca o conteúdo
    public static final String MIGRACAO_AUTH_ADMIN = "ROLE_APP_OWNER";
    public static final Set<String> EXPORT_STATUS_TODOS = Set.of(EXPORT_STATUS_REQUESTED, EXPORT_STATUS_PROCESSING,
            EXPORT_STATUS_READY, EXPORT_STATUS_DOWNLOADED, EXPORT_STATUS_EXPIRED, EXPORT_STATUS_FAILED);
    public static final String EXPORT_STATUS_INVALIDO = "Status inválido";

    // Manutenção (fatia 3)
    public static final int EXPORT_TIMEOUT_PROCESSAMENTO_MIN = 30;
    /** Espera antes de reenfileirar um batch REQUESTED esquecido (reinício do serviço) ou que falhou e aguarda retry. */
    public static final int EXPORT_ESPERA_RETRY_MIN = 5;
    public static final int EXPORT_LOTE_MANUTENCAO = 100;
    public static final String EXPORT_FALHA_TIMEOUT = "A geração da exportação excedeu o tempo limite. Solicite uma nova exportação";

    // Export — e-mails (fatia 3) e download de posse (fatia 4, spec export §7 e §10.1)
    /** O migracao-service não envia e-mail: publica aqui e o auth-service, que tem o SMTP e os usuários, envia. */
    public static final String EXPORT_TOPIC_EMAIL = "migracao.email.notification";
    public static final String EXPORT_EMAIL_PRONTO = "EXPORT_PRONTO";
    public static final String EXPORT_EMAIL_EXPIRA_EM_BREVE = "EXPORT_EXPIRA_EM_BREVE";
    public static final int EXPORT_AVISO_EXPIRACAO_HORAS = 24;
    /** Rota pública (sem sessão) do download de posse; o gateway e o InternalRequestFilter usam o mesmo prefixo. */
    public static final String EXPORT_POSSE_PREFIXO = "/migracao/exports/posse/";
    /** Uso limitado do link de posse (token = credencial sem sessão): passou disso, 404 e DOWNLOAD_DENIED. */
    public static final int EXPORT_POSSE_MAX_DOWNLOADS = 3;
    /** Ações de auditoria (Kafka audit.events) do migracao-service: trilha de quem baixou/enviou/confirmou dados do tenant. */
    public static final String AUDIT_MIGRACAO_EXPORT_BAIXADO = "MIGRACAO_EXPORT_BAIXADO";
    public static final String AUDIT_MIGRACAO_IMPORT_ENVIADO = "MIGRACAO_IMPORT_ENVIADO";
    public static final String AUDIT_MIGRACAO_IMPORT_CONFIRMADO = "MIGRACAO_IMPORT_CONFIRMADO";
    public static final String AUDIT_MIGRACAO_PREVIA_ENVIADA = "MIGRACAO_PREVIA_ENVIADA";
    public static final String AUDIT_MIGRACAO_ALVO_EXPORT = "EXPORT_BATCH";
    public static final String AUDIT_MIGRACAO_ALVO_IMPORT = "IMPORT_BATCH";
    /** Cota por tenant: exports em andamento (REQUESTED/PROCESSING) e pedidos nas últimas 24 h. Passou, 429. */
    public static final int EXPORT_MAX_ATIVOS = 2;
    public static final int EXPORT_MAX_POR_DIA = 10;
    public static final String EXPORT_LIMITE_ATIVOS = "Já há exportações em andamento. Aguarde terminarem para pedir outra.";
    public static final String EXPORT_LIMITE_DIARIO = "Limite diário de exportações atingido. Tente novamente amanhã ou fale com o suporte.";
    /** Cota por tenant: importações ainda não concluídas (nem DONE nem FAILED). */
    public static final int IMPORT_MAX_ABERTOS = 10;
    public static final String IMPORT_LIMITE_ABERTOS = "Há importações demais em aberto. Conclua ou descarte as pendentes antes de enviar outro arquivo.";
    /** IP real do cliente, resolvido pelo gateway (que descarta o que o cliente mandar com este nome). */
    public static final String HEADER_CLIENT_IP = "X-Client-Ip";

    // Import — estados do import_batch (spec migracao-dados-syax.md §5)
    public static final String IMPORT_STATUS_UPLOADED = "UPLOADED";
    public static final String IMPORT_STATUS_VALIDATING = "VALIDATING";
    public static final String IMPORT_STATUS_AWAITING_FIX = "AWAITING_FIX";
    public static final String IMPORT_STATUS_READY = "READY";
    public static final String IMPORT_STATUS_PROMOTING = "PROMOTING";
    public static final String IMPORT_STATUS_DONE = "DONE";
    public static final String IMPORT_STATUS_FAILED = "FAILED";

    // Import — estados da raw_import_row e trilhas de origem
    public static final String IMPORT_LINHA_PENDING = "PENDING";
    public static final String IMPORT_LINHA_VALID = "VALID";
    public static final String IMPORT_LINHA_ERROR = "ERROR";
    public static final String IMPORT_TRILHA_TEMPLATE = "TEMPLATE";
    public static final String IMPORT_TRILHA_SELF_MAPPED = "SELF_MAPPED";
    public static final String IMPORT_TRILHA_CONCIERGE = "CONCIERGE";

    // Import — limites (spec §10) e lotes de trabalho
    public static final int IMPORT_MAX_LINHAS = 50_000;
    /** Limite de uma célula do Excel: campo CSV maior que isso não é dado, é ataque ou arquivo quebrado (aspas sem fechar). */
    public static final int IMPORT_CAMPO_MAX_CHARS = 32_767;
    /** Tamanho da coluna failure_reason de export_batch e import_batch (VARCHAR(300)): motivo maior estoura o UPDATE. */
    public static final int MIGRACAO_FALHA_MOTIVO_MAX = 300;
    // Respostas do GlobalExceptionHandler para upload (413) e requisição multipart incompleta (400).
    public static final String UPLOAD_MUITO_GRANDE_TITULO = "Arquivo muito grande";
    public static final String UPLOAD_MUITO_GRANDE_MENSAGEM = "O arquivo enviado excede o tamanho máximo permitido.";
    public static final String REQUISICAO_INCOMPLETA_MENSAGEM = "Requisição incompleta. Confira se todos os campos e o arquivo foram enviados.";
    /** Tamanho da coluna import_batch.original_file_name. */
    public static final int IMPORT_NOME_ARQUIVO_MAX = 255;
    /** Texto que começa com um destes caracteres vira fórmula ao abrir o CSV no Excel (injeção de fórmula): o export prefixa com apóstrofo. */
    public static final String CSV_GATILHOS_FORMULA = "=+-@\t\r";
    /** Teto do que uma entrada do XLSX pode descomprimir (o limite padrão do POI é 4 GB; o upload é de até 50 MB). */
    public static final long IMPORT_XLSX_ENTRADA_MAX_BYTES = 256L * 1024 * 1024;
    /** Razão mínima compactado/descompactado do POI: abaixo disso é zip bomb (mesmo valor padrão do POI, fixado de propósito). */
    public static final double IMPORT_XLSX_RAZAO_MIN_INFLATE = 0.01;
    public static final int IMPORT_LOTE = 1000;
    public static final int IMPORT_PAGINA_ERROS_MAX = 500;
    public static final String IMPORT_EXTENSAO_XLSX = "xlsx";
    public static final String IMPORT_EXTENSAO_CSV = "csv";
    public static final String IMPORT_CONTENT_TYPE_CSV = "text/csv; charset=UTF-8";
    // Import: valores fixos do modelo, das regras e dos promotores. Validador, modelo XLSX e promoção leem daqui (uma fonte só).
    public static final String IMPORT_PESSOA_PF = "PF";
    public static final String IMPORT_PESSOA_PJ = "PJ";
    public static final List<String> IMPORT_OPCOES_PF_PJ = List.of(IMPORT_PESSOA_PF, IMPORT_PESSOA_PJ);
    public static final String IMPORT_PRODUTO_MERCADORIA = "MERCADORIA";
    public static final String IMPORT_PRODUTO_SERVICO = "SERVICO";
    public static final List<String> IMPORT_OPCOES_TIPO_PRODUTO = List.of(IMPORT_PRODUTO_MERCADORIA, IMPORT_PRODUTO_SERVICO);
    public static final List<String> IMPORT_OPCOES_IND_IE_DEST = List.of("CONTRIBUINTE_ICMS", "ISENTO", "NAO_CONTRIBUINTE");
    public static final List<String> IMPORT_OPCOES_SIM_NAO = List.of("SIM", "NAO");
    public static final String IMPORT_ROTULO_SIM = "Sim";
    public static final String IMPORT_ROTULO_NAO = "Não";
    public static final List<String> IMPORT_MODELO_COLUNAS_INSTRUCOES = List.of("Campo", "Obrigatório", "Como preencher");
    public static final Set<String> IMPORT_VALORES_VERDADEIRO = Set.of("SIM", "S", "TRUE", "VERDADEIRO", "1");
    public static final Set<String> IMPORT_VALORES_FALSO = Set.of("NAO", "N", "FALSE", "FALSO", "0");
    public static final String IMPORT_FORMATO_DATA_BR = "dd/MM/uuuu";
    // Nomes dos campos do schema canônico CUSTOMER (canonical_schema_field.field_name): o promotor lê o staging por eles.
    public static final String IMPORT_CAMPO_TIPO = "tipo";
    public static final String IMPORT_CAMPO_DOCUMENTO = "documento";
    public static final String IMPORT_CAMPO_NOME_RAZAO = "nome_razao";
    public static final String IMPORT_CAMPO_APELIDO_FANTASIA = "apelido_fantasia";
    public static final String IMPORT_CAMPO_RG = "rg";
    public static final String IMPORT_CAMPO_DATA_NASCIMENTO = "data_nascimento";
    public static final String IMPORT_CAMPO_IND_IE_DEST = "ind_ie_dest";
    public static final String IMPORT_CAMPO_ATIVO = "ativo";
    public static final Set<String> IMPORT_ENTIDADES = Set.of(MIGRACAO_ENTIDADE_CLIENTE, MIGRACAO_ENTIDADE_PRODUTO);
    // Campo que identifica o registro no destino (spec §9.1): duplicado no mesmo arquivo é erro.
    public static final java.util.Map<String, String> IMPORT_CHAVE_NATURAL = java.util.Map.of(
            MIGRACAO_ENTIDADE_CLIENTE, "documento", MIGRACAO_ENTIDADE_PRODUTO, "sku");

    // Import — tipos de dado e regras de validação de canonical_schema_field
    public static final String IMPORT_TIPO_DATE = "DATE";
    public static final String IMPORT_TIPO_BOOLEAN = "BOOLEAN";
    public static final String IMPORT_TIPO_DECIMAL = "DECIMAL";
    public static final String IMPORT_REGRA_ENUM_PF_PJ = "ENUM_PF_PJ";
    public static final String IMPORT_REGRA_CPF_CNPJ_DV = "CPF_CNPJ_DV";
    public static final String IMPORT_REGRA_NCM_8 = "NCM_8";
    public static final String IMPORT_REGRA_ENUM_TIPO_PRODUTO = "ENUM_TIPO_PRODUTO";
    public static final String IMPORT_REGRA_ENUM_IND_IE_DEST = "ENUM_IND_IE_DEST";
    public static final String IMPORT_REGRA_EAN = "EAN_DIGITOS";

    // Import — mensagens (PT-BR, acionáveis: dizem o que fazer)
    public static final String IMPORT_ENTIDADE_INVALIDA = "Tipo de importação inválido. Use Clientes ou Produtos";
    public static final String IMPORT_FORMATO_INVALIDO = "Formato de arquivo não aceito. Envie um arquivo .xlsx ou .csv";
    public static final String IMPORT_ARQUIVO_VAZIO = "Selecione um arquivo para importar";
    public static final String IMPORT_ARQUIVO_GRANDE = "O arquivo excede o limite de 50 MB. Divida-o em arquivos menores e envie um de cada vez";
    public static final String IMPORT_ARQUIVO_ILEGIVEL = "Não foi possível ler o arquivo. Confira se ele não está corrompido ou protegido por senha e baixe o modelo do SYAX para preencher";
    public static final String IMPORT_ARQUIVO_SEM_DADOS = "O arquivo não tem nenhuma linha de dados abaixo do cabeçalho";
    public static final String IMPORT_COLUNAS_AUSENTES = "O arquivo não segue o modelo do SYAX. Colunas obrigatórias ausentes: %s. Baixe o modelo e preencha-o";
    public static final String IMPORT_CAMPO_GRANDE = "O arquivo tem um campo com mais de 32.767 caracteres. Confira se há aspas sem fechar e envie novamente";
    public static final String IMPORT_LIMITE_LINHAS = "O arquivo tem mais de 50.000 linhas. Divida-o em arquivos menores e envie um de cada vez";
    public static final String IMPORT_NAO_ENCONTRADO = "Importação não encontrada";
    public static final String IMPORT_FALHA_CARGA = "Não foi possível processar o arquivo agora. Tente novamente em alguns minutos";
    public static final String IMPORT_FALHA_VALIDACAO ="Não foi possível validar o arquivo. Envie-o novamente ou contate o suporte";
    public static final String IMPORT_CAMPO_OBRIGATORIO = "Campo obrigatório";
    public static final String IMPORT_CAMPO_TAMANHO = "Máximo de %d caracteres";
    public static final String IMPORT_DATA_INVALIDA = "Data inválida. Use AAAA-MM-DD ou DD/MM/AAAA";
    public static final String IMPORT_BOOLEAN_INVALIDO = "Valor inválido. Use SIM ou NAO";
    public static final String IMPORT_DECIMAL_INVALIDO = "Número inválido";
    public static final String IMPORT_PF_PJ_INVALIDO = "Tipo inválido. Use PF ou PJ";
    public static final String IMPORT_DOCUMENTO_INVALIDO = "CPF ou CNPJ inválido (dígito verificador não confere)";
    public static final String IMPORT_DOCUMENTO_TIPO = "O documento não condiz com o tipo: PF exige CPF e PJ exige CNPJ";
    public static final String IMPORT_NCM_INVALIDO = "NCM inválido. Informe 8 dígitos";
    public static final String IMPORT_TIPO_PRODUTO_INVALIDO = "Tipo inválido. Use MERCADORIA ou SERVICO";
    public static final String IMPORT_IND_IE_INVALIDO = "Indicador inválido. Use CONTRIBUINTE_ICMS, ISENTO ou NAO_CONTRIBUINTE";
    public static final String IMPORT_EAN_INVALIDO = "Código de barras inválido. Informe 8, 12, 13 ou 14 dígitos";
    public static final String IMPORT_CHAVE_REPETIDA = "Valor repetido: já aparece na linha %d";
    // Nome do arquivo de modelo para download: modelo-{rótulo}.{xlsx|csv}
    public static final java.util.Map<String, String> IMPORT_ROTULO_ARQUIVO = java.util.Map.of(
            MIGRACAO_ENTIDADE_CLIENTE, "clientes", MIGRACAO_ENTIDADE_PRODUTO, "produtos");
    public static final String IMPORT_ABA_INSTRUCOES = "instrucoes";

    // Import — promoção (spec §11) e manutenção (spec §12/§12.1)
    public static final String IMPORT_LINHA_PROMOVIDA = "PROMOTED";
    /** Linha válida cujo registro já existia no destino: o cadastro existente é mantido, nunca sobrescrito. */
    public static final String IMPORT_LINHA_IGNORADA = "SKIPPED";
    public static final String IMPORT_ESTAB_ORDEM_MATRIZ = "0001";
    public static final int IMPORT_TIMEOUT_VALIDACAO_MIN = 15;
    public static final int IMPORT_TIMEOUT_PROMOCAO_MIN = 5;
    /** UPLOADED é transitório (carga + início da validação): parado além disso, a JVM caiu no meio. */
    public static final int IMPORT_TIMEOUT_UPLOAD_MIN = 15;
    /** Tentativas da promoção quando outra transação grava o mesmo documento no meio (unique): a 2ª já enxerga o duplicado e o ignora. */
    public static final int IMPORT_PROMOCAO_TENTATIVAS = 2;
    public static final String IMPORT_FALHA_TIMEOUT_UPLOAD = "O processamento do arquivo foi interrompido. Envie o arquivo novamente";
    public static final String IMPORT_FALHA_DESCARTADO = "Importação descartada. Envie o arquivo corrigido quando quiser";
    public static final String IMPORT_DESCARTE_INDISPONIVEL = "Esta importação não pode ser descartada agora. Só é possível descartar uma importação pronta, com erros ou aguardando o mapeamento das colunas";
    public static final int IMPORT_LOTE_MANUTENCAO = 100;
    public static final String IMPORT_PROMOCAO_INDISPONIVEL = "Esta importação não pode ser confirmada agora. Só é possível confirmar uma importação pronta, com todas as linhas válidas";
    public static final String IMPORT_FALHA_PROMOCAO = "Não foi possível concluir a importação. Nada foi gravado no cadastro; envie o arquivo novamente ou contate o suporte";
    public static final String IMPORT_FALHA_TIMEOUT_VALIDACAO = "A validação do arquivo excedeu o tempo limite. Envie o arquivo novamente";
    public static final String IMPORT_FALHA_TIMEOUT_PROMOCAO = "A confirmação da importação excedeu o tempo limite e nada foi gravado no cadastro. Envie o arquivo novamente";
    public static final String IMPORT_FALHA_RETENCAO = "O prazo de retenção do arquivo terminou e os dados foram descartados. Envie o arquivo novamente";
    public static final String IMPORT_IGNORADA_CLIENTE = "Cliente já cadastrado (ou outro estabelecimento da mesma empresa); o cadastro existente foi mantido";
    public static final String IMPORT_IGNORADA_PRODUTO = "Já existe um produto com este SKU; o cadastro existente foi mantido";

    // Import — Trilha 2, mapeamento self-service (spec §7)
    public static final String IMPORT_STATUS_AWAITING_MAPPING = "AWAITING_MAPPING";
    public static final String IMPORT_MAPEAMENTO_INDISPONIVEL = "Esta importação não está aguardando o mapeamento de colunas";
    public static final String IMPORT_MAPEAMENTO_VAZIO = "Informe a coluna do arquivo correspondente a cada campo";
    public static final String IMPORT_MAPEAMENTO_CAMPO_DESCONHECIDO = "Campo desconhecido no mapeamento: %s";
    public static final String IMPORT_MAPEAMENTO_OBRIGATORIOS = "Associe uma coluna do arquivo a todos os campos obrigatórios. Faltam: %s";
    public static final String IMPORT_MAPEAMENTO_COLUNA_INEXISTENTE = "A coluna \"%s\" não existe no arquivo enviado";
    public static final String IMPORT_MAPEAMENTO_COLUNA_REPETIDA = "A coluna \"%s\" foi associada a mais de um campo";

    // Import — Trilha 3, concierge (spec §8) e medição do SLA (spec §13)
    public static final String IMPORT_STATUS_AWAITING_CONCIERGE = "AWAITING_CONCIERGE";
    public static final int IMPORT_CONCIERGE_PRAZO_HORAS = 48;
    public static final int IMPORT_CONCIERGE_MAX_REJEICOES = 3;
    /** Prazo do regime (cliente 9+): 1 semana. Spec migracao §13.1. */
    public static final int IMPORT_ONBOARDING_ALERTA_DIAS = 7;
    /** Calibração (clientes 1 a 3): sem garantia de prazo, o foco é maturar o template. A posição é a ordem de início do onboarding. */
    public static final int IMPORT_SLA_CALIBRACAO_ATE = 3;
    /** Estabilização (clientes 4 a 8): 1 a 2 semanas; o alerta usa o teto (14 dias) para não gritar com quem ainda está no prazo. */
    public static final int IMPORT_SLA_ESTABILIZACAO_ATE = 8;
    public static final int IMPORT_SLA_ESTABILIZACAO_DIAS = 14;
    /** Entidades que fecham o onboarding no MVP; CHART_OF_ACCOUNTS e OPENING_BALANCE entram com o financeiro-service (fatia 9). */
    public static final Set<String> IMPORT_ONBOARDING_OBRIGATORIAS = IMPORT_ENTIDADES;
    /** Arquivos que o cliente pode mandar ao concierge: ele normaliza à mão, então aceita mais que o upload comum. */
    public static final Set<String> IMPORT_CONCIERGE_EXTENSOES = Set.of("xlsx", "xls", "csv", "ods", "pdf", "txt", "zip");
    public static final String IMPORT_CONCIERGE_FORMATO_INVALIDO = "Formato de arquivo não aceito. Envie .xlsx, .xls, .csv, .ods, .pdf, .txt ou .zip";
    public static final String IMPORT_CONCIERGE_PREVIA_INDISPONIVEL = "Esta importação não está na fila do concierge";
    public static final String IMPORT_CONCIERGE_REJEICAO_INDISPONIVEL = "Só é possível recusar a prévia de uma importação do concierge que esteja pronta ou com erros";
    public static final String IMPORT_CONCIERGE_SEM_ARQUIVO = "O cliente não enviou arquivo neste pedido; combine o envio direto com ele";
    public static final String IMPORT_CONCIERGE_MOTIVO_RECUSA = "Prévia recusada pelo cliente; o concierge vai preparar uma nova";
    public static final String IMPORT_ALERTA_CONCIERGE_VENCIDO = "SLA do concierge vencido: batch {} do tenant {} (prazo {})";
    public static final String IMPORT_ALERTA_ONBOARDING_ABERTO = "Onboarding aberto há mais de {} dias: tenant {} (desde {})";
}
