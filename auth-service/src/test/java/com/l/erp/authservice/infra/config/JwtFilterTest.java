package com.l.erp.authservice.infra.config;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;

class JwtFilterTest {

    private static final String SECRET = "test-secret-32chars-minimum-xxxxxxxxxxx";

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void tokenDeConvite_naoAutentica_retorna401() throws Exception {
        var filter = new JwtFilter();
        ReflectionTestUtils.setField(filter, "secret", SECRET);
        String invitation = JWT.create()
                .withIssuer(Constants.ISSUER)
                .withSubject("42")
                .withClaim("type", "INVITATION")
                .sign(Algorithm.HMAC256(SECRET));
        var req = new MockHttpServletRequest("GET", "/auth/users");
        req.addHeader("Authorization", "Bearer " + invitation);
        var res = new MockHttpServletResponse();
        var chain = new MockFilterChain();

        filter.doFilter(req, res, chain);

        assertThat(res.getStatus()).isEqualTo(401);
        assertThat(chain.getRequest()).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
    }
}
