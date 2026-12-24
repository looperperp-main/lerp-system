package com.l.erp.partnerservice.infra.filter;

import java.util.List;
import java.util.ArrayList;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import com.l.erp.common.util.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Set;

/**
 * Garante que apenas requests originados do gateway (com X-User-Id injetado e o segredo
 * interno válido, issue #62) acessem endpoints protegidos. Substitui a confiança implícita
 * no anyRequest().permitAll() da SecurityConfig.
 */
@Component
public class InternalRequestFilter extends OncePerRequestFilter {

    @Value("${internal.gateway.secret}")
    private String internalSecret;

    private static final Set<String> PUBLIC_EXACT = Set.of(
            "/actuator/health",
            "/actuator/info",
            // prometheus: alvo de scrape do Prometheus, que chega sem token nenhum.
            // Somente leitura e sem label de alta cardinalidade (nada de tenantId).
            "/actuator/prometheus"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();

        if (isPublic(request.getMethod(), path)) {
            chain.doFilter(request, response);
            return;
        }

        if (!hasValidInternalSecret(request)) {
            unauthorized(response);
            return;
        }

        // Painel de diagnóstico (proxy interno): vale o segredo interno, não há usuário (mesmo padrão do auth-service).
        if (path.startsWith("/actuator/loggers")) {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    Constants.AUTHORITY_INTERNAL, null, List.of(new SimpleGrantedAuthority(Constants.AUTHORITY_INTERNAL))));
            chain.doFilter(request, response);
            return;
        }

        if (request.getHeader(Constants.HEADER_USER_ID) == null) {
            unauthorized(response);
            return;
        }

        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                request.getHeader(Constants.HEADER_USER_ID), null,
                parseAuthorities(request.getHeader(Constants.HEADER_AUTHORITIES))));

        chain.doFilter(request, response);
    }

    private boolean hasValidInternalSecret(HttpServletRequest request) {
        String received = request.getHeader(Constants.HEADER_INTERNAL_SECRET);
        return received != null && MessageDigest.isEqual(
                received.getBytes(StandardCharsets.UTF_8), internalSecret.getBytes(StandardCharsets.UTF_8));
    }

    private void unauthorized(HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setContentType("application/json");
        response.getWriter().write("{\"status\":401,\"error\":\"Unauthorized\"}");
    }

    private boolean isPublic(String method, String path) {
        if (PUBLIC_EXACT.contains(path)) return true;
        // POST /api/v1/partners — solicitação pública de parceria (público no gateway)
        if ("POST".equalsIgnoreCase(method) && "/api/v1/partners".equals(path)) return true;
        // Documentação OpenAPI / Swagger UI
        if (path.startsWith("/v3/api-docs") || path.startsWith("/swagger-ui")) return true;
        // GET /api/v1/partners/cnpj/** — consulta pública de CNPJ
        if (path.startsWith("/api/v1/partners/cnpj/")) return true;
        return false;
    }

    private List<GrantedAuthority> parseAuthorities(String header) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (header != null) {
            for (String a : header.split(",")) {
                if (!a.isBlank()) {
                    authorities.add(new SimpleGrantedAuthority(a.trim()));
                }
            }
        }
        return authorities;
    }
}