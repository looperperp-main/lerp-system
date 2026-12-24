package com.l.erp.emissaofiscalservice.services.nfse;

import com.l.erp.common.api.dto.AuditEventDTO;
import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.emissaofiscalservice.api.dto.ParametrosEmissaoDTO;
import com.l.erp.emissaofiscalservice.domain.ParametroPlataforma;
import com.l.erp.emissaofiscalservice.infra.kafka.AuditProducerService;
import com.l.erp.emissaofiscalservice.repository.ParametroPlataformaRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Parâmetros do ADN editáveis sem redeploy (issue #110): o valor do banco vence a variável de ambiente. */
@Service
public class ParametrosEmissaoService {

    // ponytail: lê o banco a cada uso (leitura por chave primária); cache se o volume pedir
    private final ParametroPlataformaRepository repository;
    private final AuditProducerService auditProducerService;
    private final ObjectMapper objectMapper;
    private final ParametrosEmissaoDTO padroes;

    public ParametrosEmissaoService(ParametroPlataformaRepository repository,
                                    AuditProducerService auditProducerService,
                                    ObjectMapper objectMapper,
                                    @Value("${emissao.nfse.versao-leiaute}") String versaoLeiaute,
                                    @Value("${emissao.nfse.adn.sefin-url-homologacao}") String sefinHomologacao,
                                    @Value("${emissao.nfse.adn.sefin-url-producao}") String sefinProducao) {
        this.repository = repository;
        this.auditProducerService = auditProducerService;
        this.objectMapper = objectMapper;
        this.padroes = new ParametrosEmissaoDTO(versaoLeiaute, sefinHomologacao, sefinProducao, null);
    }

    public String versaoLeiaute() {
        return valorOu(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE, padroes.versaoLeiaute());
    }

    public String urlSefin(boolean producao) {
        return producao
                ? valorOu(Constants.PARAMETRO_NFSE_SEFIN_PRODUCAO, padroes.sefinProducao())
                : valorOu(Constants.PARAMETRO_NFSE_SEFIN_HOMOLOGACAO, padroes.sefinHomologacao());
    }

    /** {@code null} quando nada foi gravado: quem pede a emissão usa a própria variável de ambiente. */
    public String ambiente() {
        return valorOu(Constants.PARAMETRO_EMISSAO_AMBIENTE, null);
    }

    public ParametrosEmissaoDTO.Response consultar() {
        return new ParametrosEmissaoDTO.Response(new ParametrosEmissaoDTO(
                valorOu(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE, null),
                valorOu(Constants.PARAMETRO_NFSE_SEFIN_HOMOLOGACAO, null),
                valorOu(Constants.PARAMETRO_NFSE_SEFIN_PRODUCAO, null),
                ambiente()), padroes);
    }

    /** Substitui os quatro valores; campo vazio apaga o gravado e volta ao padrão. */
    @Transactional
    public ParametrosEmissaoDTO.Response salvar(ParametrosEmissaoDTO novos, UUID userId) {
        Map<String, String> valores = new LinkedHashMap<>();
        valores.put(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE, limpar(novos.versaoLeiaute()));
        valores.put(Constants.PARAMETRO_NFSE_SEFIN_HOMOLOGACAO, limpar(novos.sefinHomologacao()));
        valores.put(Constants.PARAMETRO_NFSE_SEFIN_PRODUCAO, limpar(novos.sefinProducao()));
        valores.put(Constants.PARAMETRO_EMISSAO_AMBIENTE, limpar(novos.ambiente()));
        validar(valores);

        valores.forEach((chave, valor) -> {
            if (valor == null) {
                repository.findById(chave).ifPresent(repository::delete);
            } else {
                repository.save(new ParametroPlataforma(chave, valor, userId, OffsetDateTime.now()));
            }
        });
        auditProducerService.sendAuditEvent(new AuditEventDTO(
                Constants.AUDIT_ACTION_UPDATE_PARAMETRO_EMISSAO, userId, Constants.TARGET_TYPE_PARAMETRO_EMISSAO,
                null, "SUCCESS", objectMapper.writeValueAsString(valores), null, Instant.now()));
        return consultar();
    }

    private static void validar(Map<String, String> valores) {
        String versao = valores.get(Constants.PARAMETRO_NFSE_VERSAO_LEIAUTE);
        if (versao != null && !versao.matches(Constants.PARAMETRO_VERSAO_LEIAUTE_REGEX)) {
            throw invalido(Constants.PARAMETRO_ERRO_VERSAO);
        }
        validarUrl(valores.get(Constants.PARAMETRO_NFSE_SEFIN_HOMOLOGACAO));
        validarUrl(valores.get(Constants.PARAMETRO_NFSE_SEFIN_PRODUCAO));
        String ambiente = valores.get(Constants.PARAMETRO_EMISSAO_AMBIENTE);
        if (ambiente != null && !Set.of("HOMOLOGACAO", "PRODUCAO").contains(ambiente)) {
            throw invalido(Constants.PARAMETRO_ERRO_AMBIENTE);
        }
    }

    private static void validarUrl(String url) {
        if (url == null) {
            return;
        }
        try {
            URI uri = URI.create(url);
            if ("https".equals(uri.getScheme()) && uri.getUserInfo() == null && uri.getHost() != null
                    && uri.getHost().endsWith(Constants.PARAMETRO_SEFIN_DOMINIO)) {
                return;
            }
        } catch (IllegalArgumentException ignorada) {
            // URL malformada: mesma resposta das demais inválidas
        }
        throw invalido(Constants.PARAMETRO_ERRO_URL);
    }

    private static BusinessException invalido(String mensagem) {
        return new BusinessException(mensagem, HttpStatus.BAD_REQUEST);
    }

    private static String limpar(String valor) {
        return valor == null || valor.isBlank() ? null : valor.strip();
    }

    private String valorOu(String chave, String padrao) {
        return repository.findById(chave).map(ParametroPlataforma::getValor).orElse(padrao);
    }
}
