package com.l.erp.billingservice.infra.filter;

import com.l.erp.common.util.Constants;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;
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

    // Paths que o gateway roteia sem autenticação (ver SecurityConfig do gateway)
    private static final Set<String> PUBLIC_EXACT = Set.of(
            "/api/v1/webhooks/asaas",
            "/api/v1/plans",
            "/actuator/health",
            "/actuator/info",
            // prometheus: alvo de scrape do Prometheus, que chega sem token nenhum.
            // Somente leitura e sem label de alta cardinalidade (nada de tenantId/id de pagamento).
            "/actuator/prometheus"
    );

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        if (isPublic(path, method)) {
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

        String userId = request.getHeader(Constants.HEADER_USER_ID);
        if (userId == null) {
            unauthorized(response);
            return;
        }

        // Popula o SecurityContext com as authorities injetadas pelo gateway (X-Authorities, header
        // protegido contra forja). Habilita @PreAuthorize/@Secured nos endpoints (ex.: REPASSE_EXECUTE).
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(userId, null, parseAuthorities(request.getHeader(Constants.HEADER_AUTHORITIES))));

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

    private List<GrantedAuthority> parseAuthorities(String header) {
        List<GrantedAuthority> authorities = new ArrayList<>();
        if (header != null && !header.isBlank()) {
            for (String a : header.split(",")) {
                String code = a.trim();
                if (!code.isEmpty()) {
                    authorities.add(new SimpleGrantedAuthority(code));
                }
            }
        }
        return authorities;
    }

    private boolean isPublic(String path, String method) {
        if (PUBLIC_EXACT.contains(path)) return true;
        // Documentação OpenAPI / Swagger UI
        if (path.startsWith("/v3/api-docs") || path.startsWith("/swagger-ui")) return true;
        // POST /api/v1/partners — registro de parceiro via billing (público no gateway)
        if (HttpMethod.POST.matches(method) && "/api/v1/partners".equals(path)) return true;
        return false;
    }
}