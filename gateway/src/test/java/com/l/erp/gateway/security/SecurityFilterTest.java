package com.l.erp.gateway.security;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import jakarta.servlet.FilterChain;
import jakarta.servlet.http.HttpServletRequest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityFilterTest {

    private static final String SECRET = "test-secret-with-at-least-32-characters-long!!";
    private static final String INTERNAL_SECRET = "test-internal-secret";
    private static final String ISSUER = "L-ERP-auth-service";

    private SecurityFilter filter;

    @BeforeEach
    void setUp() {
        filter = new SecurityFilter();
        ReflectionTestUtils.setField(filter, "secret", SECRET);
        ReflectionTestUtils.setField(filter, "internalSecret", INTERNAL_SECRET);
        SecurityContextHolder.clearContext();
    }

    private String tokenTenant() {
        return JWT.create()
                .withIssuer(ISSUER)
                .withSubject("user-1")
                .withClaim("loginType", "TENANT")
                .withClaim("tenantId", 42L)
                .withClaim("isOwner", true)
                .sign(Algorithm.HMAC256(SECRET));
    }

    /** FilterChain que captura a request encaminhada (ou null se não chamado). */
    private static class CapturingChain implements FilterChain {
        HttpServletRequest forwarded;
        boolean called;
        @Override public void doFilter(jakarta.servlet.ServletRequest req, jakarta.servlet.ServletResponse res) {
            called = true;
            forwarded = (HttpServletRequest) req;
        }
    }

    /**
     * O preflight CORS real (com Origin) nunca chega aqui — é resolvido pelo CorsFilter do
     * Spring Security antes deste filtro na chain (ver SecurityConfig). Um OPTIONS "cru" sem
     * token, batendo direto neste filtro isolado (como em um teste unitário ou uma request
     * fora do fluxo de preflight), segue a mesma regra de qualquer outro método: sem
     * Authorization em path protegido → 401 (4.7).
     */
    @Test
    void optionsSemToken_emPathProtegido_retorna401_semChamarChain() throws Exception {
        var req = new MockHttpServletRequest("OPTIONS", "/cadastro/api/v1/produtos");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.called).isFalse();
    }

    @Test
    void actuatorPrometheus_passaSemToken() throws Exception {
        var chain = new CapturingChain();

        filter.doFilter(new MockHttpServletRequest("GET", "/actuator/prometheus"), new MockHttpServletResponse(), chain);

        assertThat(chain.called).isTrue();
    }

    @Test
    void actuatorMetrics_semToken_retorna401() throws Exception {
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(new MockHttpServletRequest("GET", "/actuator/metrics"), res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.called).isFalse();
    }

    @Test
    void publicPath_passaSemToken() throws Exception {
        var req = new MockHttpServletRequest("POST", "/auth/login");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.called).isTrue();
    }

    @Test
    void publicPath_recebeSegredoInternoDoGateway() throws Exception {
        var req = new MockHttpServletRequest("POST", "/auth/login");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.forwarded.getHeader("X-Internal-Secret")).isEqualTo(INTERNAL_SECRET);
    }

    @Test
    void downloadDePosse_passaSemToken_comSegredoInternoEIpDoCliente() throws Exception {
        var req = new MockHttpServletRequest("GET", "/migracao/exports/posse/abc123");
        req.setRemoteAddr("203.0.113.9");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.called).isTrue();
        assertThat(chain.forwarded.getHeader("X-Internal-Secret")).isEqualTo(INTERNAL_SECRET);
        assertThat(chain.forwarded.getHeader("X-Client-Ip")).isEqualTo("203.0.113.9");
        assertThat(chain.forwarded.getHeader("X-User-Id")).isNull();     // sem sessão: nenhuma identidade é inventada
    }

    @Test
    void ipDoClienteForjadoNaRotaPublica_eSubstituidoPeloIpReal() throws Exception {
        var req = new MockHttpServletRequest("GET", "/migracao/exports/posse/abc123");
        req.setRemoteAddr("203.0.113.9");
        req.addHeader("X-Client-Ip", "1.1.1.1");                       // tentativa de forjar a auditoria
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.forwarded.getHeader("X-Client-Ip")).isEqualTo("203.0.113.9");
    }

    @Test
    void xForwardedForSoValeQuandoAConexaoVemDeProxyConfiavel() throws Exception {
        ReflectionTestUtils.setField(filter, "trustedProxies", "10.0.0.5");
        var confiavel = new MockHttpServletRequest("GET", "/migracao/exports/posse/abc123");
        confiavel.setRemoteAddr("10.0.0.5");
        confiavel.addHeader("X-Forwarded-For", "198.51.100.7, 10.0.0.5");
        var estranho = new MockHttpServletRequest("GET", "/migracao/exports/posse/abc123");
        estranho.setRemoteAddr("203.0.113.9");
        estranho.addHeader("X-Forwarded-For", "198.51.100.7");
        var c1 = new CapturingChain();
        var c2 = new CapturingChain();

        filter.doFilter(confiavel, new MockHttpServletResponse(), c1);
        filter.doFilter(estranho, new MockHttpServletResponse(), c2);

        assertThat(c1.forwarded.getHeader("X-Client-Ip")).isEqualTo("198.51.100.7");
        assertThat(c2.forwarded.getHeader("X-Client-Ip")).isEqualTo("203.0.113.9");     // XFF de quem não é proxy é ignorado
    }

    @Test
    void ipDoClienteForjadoEmRotaAutenticada_eDescartado() throws Exception {
        var req = new MockHttpServletRequest("GET", "/migracao/exports");
        req.addHeader("Authorization", "Bearer " + tokenTenant());
        req.addHeader("X-Client-Ip", "1.1.1.1");
        var chain = new CapturingChain();

        filter.doFilter(req, new MockHttpServletResponse(), chain);

        assertThat(chain.forwarded.getHeader("X-Client-Ip")).isNull();
    }

    @Test
    void semAuthorizationHeader_emPathProtegido_retorna401() throws Exception {
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.called).isFalse();
    }

    @Test
    void tokenValido_injetaHeadersDeIdentidade_eEncaminha() throws Exception {
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + tokenTenant());
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.called).isTrue();
        assertThat(chain.forwarded.getHeader("X-User-Id")).isEqualTo("user-1");
        assertThat(chain.forwarded.getHeader("X-Tenant-Id")).isEqualTo("42");
        assertThat(chain.forwarded.getHeader("X-Is-Owner")).isEqualTo("true");
        assertThat(chain.forwarded.getHeader("X-Internal-Secret")).isEqualTo(INTERNAL_SECRET);
    }

    @Test
    void headerInternoDeSegredoForjadoPeloCliente_eDescartado() throws Exception {
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + tokenTenant());
        req.addHeader("X-Internal-Secret", "segredo-forjado-pelo-cliente");
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(chain.forwarded.getHeader("X-Internal-Secret")).isEqualTo(INTERNAL_SECRET);
    }

    @Test
    void headerInternoForjadoPeloCliente_eDescartado() throws Exception {
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + tokenTenant());
        req.addHeader("X-Tenant-Id", "999"); // tenant forjado pelo cliente
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        // o wrapper só expõe o tenant derivado do JWT, nunca o forjado
        assertThat(chain.forwarded.getHeader("X-Tenant-Id")).isEqualTo("42");
    }

    @Test
    void tokenExpirado_retorna401_comHeaderTokenExpired() throws Exception {
        String expired = JWT.create()
                .withIssuer(ISSUER)
                .withSubject("user-1")
                .withClaim("loginType", "TENANT")
                .withClaim("tenantId", 42L)
                .withExpiresAt(new java.util.Date(System.currentTimeMillis() - 1000))
                .sign(Algorithm.HMAC256(SECRET));
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + expired);
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(res.getHeader("X-Token-Expired")).isEqualTo("true");
        assertThat(chain.called).isFalse();
    }

    @Test
    void tokenComAssinaturaInvalida_retorna401() throws Exception {
        String forged = JWT.create()
                .withIssuer(ISSUER)
                .withSubject("user-1")
                .withClaim("loginType", "TENANT")
                .sign(Algorithm.HMAC256("outro-secret-com-32-caracteres-de-tamanho!"));
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + forged);
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.called).isFalse();
    }

    @Test
    void tokenDeConvite_naoValeComoSessao_retorna401() throws Exception {
        String invitation = JWT.create()
                .withIssuer(ISSUER)
                .withSubject("42")
                .withClaim("type", "INVITATION")
                .sign(Algorithm.HMAC256(SECRET));
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + invitation);
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.called).isFalse();
    }

    @Test
    void jwtSecretCurto_impedeOStartup() {
        ReflectionTestUtils.setField(filter, "secret", "curto");

        assertThatThrownBy(filter::validateSecret).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void loginPartner_emPathNaoPermitido_retorna403() throws Exception {
        String partnerToken = JWT.create()
                .withIssuer(ISSUER)
                .withSubject("partner-1")
                .withClaim("loginType", "PARTNER")
                .withClaim("partnerId", "p-1")
                .sign(Algorithm.HMAC256(SECRET));
        var req = new MockHttpServletRequest("GET", "/cadastro/api/v1/produtos");
        req.addHeader("Authorization", "Bearer " + partnerToken);
        var res = new MockHttpServletResponse();
        var chain = new CapturingChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(403);
        assertThat(chain.called).isFalse();
    }
}