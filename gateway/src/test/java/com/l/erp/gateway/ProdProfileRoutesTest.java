package com.l.erp.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PropertiesLoaderUtils;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class ProdProfileRoutesTest {

    // Uma rota no profile prod apagaria todas as do application.yml (listas não são mescladas).
    @Test
    void profileProd_naoRedefineRotas() throws IOException {
        var prod = PropertiesLoaderUtils.loadProperties(new ClassPathResource("application-prod.properties"));

        assertThat(prod.stringPropertyNames()).noneMatch(k -> k.startsWith("spring.cloud.gateway"));
    }
}
