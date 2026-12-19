package com.l.erp.emissaofiscalservice.services.certificado;

import com.l.erp.common.exception.custom.BusinessException;
import com.l.erp.common.util.Constants;
import com.l.erp.emissaofiscalservice.domain.CertificadoDigital;
import com.l.erp.emissaofiscalservice.repository.CertificadoDigitalRepository;
import com.l.erp.emissaofiscalservice.services.crypto.EnvelopeEncryptionService;
import com.l.erp.emissaofiscalservice.util.SecurityUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import javax.naming.InvalidNameException;
import javax.naming.ldap.LdapName;
import javax.naming.ldap.Rdn;
import javax.security.auth.x500.X500Principal;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.X509Certificate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Enumeration;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Upload de certificado A1 (.pfx) por emitente — spec/modulos/emissao-fiscal/emissao-fiscal.md
 * §3 item 1. Duas validações síncronas antes de aceitar o certificado, na mesma linha do que a spec
 * pede antes de assinar/transmitir (aqui, antes mesmo de guardar):
 * <ul>
 *   <li>o arquivo abre como PKCS12 com a senha informada (senão a senha está errada);</li>
 *   <li>o CNPJ do subject do X.509 bate com o CNPJ do emitente informado por quem chama — este
 *   serviço nunca busca o emitente em cadastro-service (spec §2), quem chama já resolveu o CNPJ e
 *   manda no payload (identificador neutro, sem acoplar a "Estabelecimento" do erp-vsd — §2).</li>
 * </ul>
 */
@Service
public class CertificadoDigitalService {

    private static final Logger log = LoggerFactory.getLogger(CertificadoDigitalService.class);
    private static final Pattern CNPJ_NO_SUBJECT = Pattern.compile("(\\d{14})");

    private final CertificadoDigitalRepository repository;
    private final EnvelopeEncryptionService envelopeEncryptionService;

    public CertificadoDigitalService(CertificadoDigitalRepository repository,
                                      EnvelopeEncryptionService envelopeEncryptionService) {
        this.repository = repository;
        this.envelopeEncryptionService = envelopeEncryptionService;
    }

    @Transactional
    public CertificadoDigital upload(UUID emitenteId, String cnpjEmitente, MultipartFile arquivoPfx, String senha) {
        Long tenantId = SecurityUtils.getCurrentTenantId()
                .orElseThrow(() -> new BusinessException("Tenant não identificado.", HttpStatus.UNAUTHORIZED));

        X509Certificate certificado = abrirEValidarPfx(arquivoPfx, senha);
        String cnpjDoCertificado = extrairCnpjDoSubject(certificado);
        String cnpjInformadoNormalizado = somenteDigitos(cnpjEmitente);

        if (!cnpjDoCertificado.equals(cnpjInformadoNormalizado)) {
            throw new BusinessException(
                    "CNPJ do certificado (" + cnpjDoCertificado + ") não confere com o CNPJ do emitente informado.",
                    HttpStatus.BAD_REQUEST);
        }

        CertificadoDigital entidade = repository.findByTenantIdAndEmitenteId(tenantId, emitenteId)
                .orElseGet(CertificadoDigital::new);
        entidade.setTenantId(tenantId);
        entidade.setEmitenteId(emitenteId);
        entidade.setCnpjSubject(cnpjDoCertificado);
        entidade.setKekVersion(EnvelopeEncryptionService.KEK_VERSION_ATUAL);
        entidade.setCertificadoCifrado(envelopeEncryptionService.cifrar(lerBytes(arquivoPfx), tenantId, emitenteId));
        entidade.setSenhaCifrada(envelopeEncryptionService.cifrar(senha.getBytes(), tenantId, emitenteId));
        entidade.setCertificadoValidoAte(certificado.getNotAfter().toInstant().atOffset(ZoneOffset.UTC));
        entidade.setAlertaEnviado(false);
        entidade.setAtivo(true);
        OffsetDateTime agora = OffsetDateTime.now();
        entidade.setUpdatedAt(agora);
        if (entidade.getCreatedAt() == null) {
            entidade.setCreatedAt(agora);
        }

        return repository.save(entidade);
    }

    @Transactional(readOnly = true)
    public Optional<CertificadoDigital> buscar(UUID emitenteId) {
        Long tenantId = SecurityUtils.getCurrentTenantId()
                .orElseThrow(() -> new BusinessException("Tenant não identificado.", HttpStatus.UNAUTHORIZED));
        return repository.findByTenantIdAndEmitenteId(tenantId, emitenteId);
    }

    /**
     * Guardrail de posse: antes de decifrar o .pfx pra assinar/transmitir, confere que o certificado
     * pertence ao tenant e ao emitente do documento. A busca já filtra por tenant (e há o
     * {@code @Filter}), então isto só dispara se algo furar essas camadas — defesa em profundidade, o
     * documento nunca pode ser assinado com a chave de outro tenant. Erro genérico de propósito: não
     * revela de quem é o certificado.
     */
    public void exigirPosse(CertificadoDigital certificado, Long tenantIdDoDocumento, UUID emitenteIdDoDocumento) {
        boolean doMesmoTenant = tenantIdDoDocumento != null && tenantIdDoDocumento.equals(certificado.getTenantId());
        boolean doMesmoEmitente = emitenteIdDoDocumento != null && emitenteIdDoDocumento.equals(certificado.getEmitenteId());
        if (!doMesmoTenant || !doMesmoEmitente) {
            log.error("Certificado {} não pertence ao tenant/emitente do documento (tenant={}, emitente={}). Emissão bloqueada.",
                    certificado.getId(), tenantIdDoDocumento, emitenteIdDoDocumento);
            throw new BusinessException(Constants.EMISSAO_ERRO_CERTIFICADO_DE_OUTRO_TENANT, HttpStatus.UNPROCESSABLE_ENTITY);
        }
    }

    /** Decifra o .pfx e devolve o {@link KeyStore} pronto pra assinatura (usado pela Etapa 2+). */
    public KeyStore abrirKeyStore(CertificadoDigital certificadoDigital, char[] senha) {
        try {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            byte[] pfxDecifrado = decifrar(certificadoDigital, certificadoDigital.getCertificadoCifrado());
            keyStore.load(new ByteArrayInputStream(pfxDecifrado), senha);
            return keyStore;
        } catch (GeneralSecurityException | IOException e) {
            throw new IllegalStateException("Falha ao abrir o certificado digital decifrado.", e);
        }
    }

    /** Decifra um campo do certificado usando a versão gravada nele (v1 legado sem AAD, v2 com AAD tenant:emitente). */
    public byte[] decifrar(CertificadoDigital certificado, byte[] blob) {
        return envelopeEncryptionService.decifrar(blob, certificado.getKekVersion(),
                certificado.getTenantId(), certificado.getEmitenteId());
    }

    private X509Certificate abrirEValidarPfx(MultipartFile arquivoPfx, String senha) {
        try (InputStream is = arquivoPfx.getInputStream()) {
            KeyStore keyStore = KeyStore.getInstance("PKCS12");
            keyStore.load(is, senha.toCharArray());

            Enumeration<String> aliases = keyStore.aliases();
            if (!aliases.hasMoreElements()) {
                throw new BusinessException("Certificado A1 sem nenhum alias — arquivo inválido.", HttpStatus.BAD_REQUEST);
            }
            String alias = aliases.nextElement();
            X509Certificate certificado = (X509Certificate) keyStore.getCertificate(alias);
            if (certificado == null) {
                throw new BusinessException("Não foi possível ler o certificado X.509 do arquivo enviado.", HttpStatus.BAD_REQUEST);
            }
            return certificado;
        } catch (BusinessException e) {
            throw e;
        } catch (Exception e) {
            throw new BusinessException(
                    "Não foi possível abrir o certificado A1 — verifique o arquivo .pfx e a senha.",
                    HttpStatus.BAD_REQUEST);
        }
    }

    private String extrairCnpjDoSubject(X509Certificate certificado) {
        X500Principal subject = certificado.getSubjectX500Principal();
        Matcher matcher = CNPJ_NO_SUBJECT.matcher(subject.getName());
        if (!matcher.find()) {
            throw new BusinessException(
                    "Não foi possível extrair o CNPJ do subject do certificado (padrão e-CNPJ ICP-Brasil).",
                    HttpStatus.BAD_REQUEST);
        }
        return matcher.group(1);
    }

    /** CN do subject sem o sufixo ":CNPJ" do ICP-Brasil; null se não houver CN (campo é só de exibição). */
    private String extrairNomeDoSubject(X509Certificate certificado) {
        try {
            for (Rdn rdn : new LdapName(certificado.getSubjectX500Principal().getName()).getRdns()) {
                if ("CN".equalsIgnoreCase(rdn.getType())) {
                    return rdn.getValue().toString().replaceFirst(":\\d{14}$", "").trim();
                }
            }
        } catch (InvalidNameException e) {
            log.warn("Subject do certificado fora do padrão; nome do titular não extraído.");
        }
        return null;
    }

    private String somenteDigitos(String texto) {
        return texto == null ? "" : texto.replaceAll("\\D", "");
    }

    private byte[] lerBytes(MultipartFile arquivo) {
        try {
            return arquivo.getBytes();
        } catch (IOException e) {
            throw new BusinessException("Falha ao ler o arquivo do certificado.", HttpStatus.BAD_REQUEST);
        }
    }
}
