package com.l.erp.gateway;

import com.l.erp.gateway.security.SecurityFilter;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import static org.springframework.security.config.http.SessionCreationPolicy.STATELESS;

@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(org.springframework.security.config.annotation.web.builders.HttpSecurity http, SecurityFilter securityFilter) throws Exception {
        return http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Actuator dos serviços downstream (chegaria via StripPrefix) nunca passa pelo gateway.
                        .requestMatchers("/*/actuator/**").denyAll()
                        .requestMatchers("/auth/**", "/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        // prometheus: alvo de scrape do Prometheus, que chega sem token nenhum.
                        // /actuator/metrics/** segue restrito — é API navegável, expõe mais que o dump de scrape.
                        .requestMatchers("/actuator/prometheus").permitAll()
                        .requestMatchers("/actuator/metrics/**").hasAuthority("ROLE_APP_OWNER")
                        .requestMatchers(HttpMethod.POST, "/billing/api/v1/partners").permitAll()
                        .requestMatchers(HttpMethod.GET, "/billing/api/v1/plans").permitAll()
                        .requestMatchers("/billing/api/v1/webhooks/asaas").permitAll()
                        .requestMatchers("/partner/api/v1/partners/cnpj/**").permitAll()
                        .requestMatchers(HttpMethod.POST, "/partner/api/v1/partners").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(securityFilter, UsernamePasswordAuthenticationFilter.class)
                .httpBasic(Customizer.withDefaults())
                .build();
    }

    // securityFilter já roda dentro da FilterChainProxy via addFilterBefore acima. Sem isso, o
    // @Component faz o Spring Boot registrar a mesma instância de novo como filtro de servlet
    // standalone — toda request passaria pelo filtro duas vezes (4.7).
    @Bean
    public FilterRegistrationBean<SecurityFilter> securityFilterRegistration(SecurityFilter securityFilter) {
        FilterRegistrationBean<SecurityFilter> registration = new FilterRegistrationBean<>(securityFilter);
        registration.setEnabled(false);
        return registration;
    }
}
