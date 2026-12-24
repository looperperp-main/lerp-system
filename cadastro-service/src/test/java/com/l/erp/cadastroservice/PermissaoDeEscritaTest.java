package com.l.erp.cadastroservice;

import com.l.erp.cadastroservice.api.controllers.ClienteController;
import com.l.erp.cadastroservice.api.controllers.CondicaoPagamentoController;
import com.l.erp.cadastroservice.api.controllers.CondicaoPagamentoParcelaController;
import com.l.erp.cadastroservice.api.controllers.ContatoController;
import com.l.erp.cadastroservice.api.controllers.DepositoController;
import com.l.erp.cadastroservice.api.controllers.EnderecoController;
import com.l.erp.cadastroservice.api.controllers.EstabelecimentoController;
import com.l.erp.cadastroservice.api.controllers.FornecedorController;
import com.l.erp.cadastroservice.api.controllers.GrupoClienteController;
import com.l.erp.cadastroservice.api.controllers.GrupoClienteTabelaPrecoController;
import com.l.erp.cadastroservice.api.controllers.PessoaController;
import com.l.erp.cadastroservice.api.controllers.ProdutoCategoriaController;
import com.l.erp.cadastroservice.api.controllers.ProdutoController;
import com.l.erp.cadastroservice.api.controllers.TabelaPrecoController;
import com.l.erp.cadastroservice.api.controllers.TransportadoraController;
import com.l.erp.cadastroservice.api.controllers.VendedorController;
import org.junit.jupiter.api.Test;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestMethod;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class PermissaoDeEscritaTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
            ClienteController.class,
            CondicaoPagamentoController.class,
            CondicaoPagamentoParcelaController.class,
            ContatoController.class,
            DepositoController.class,
            EnderecoController.class,
            EstabelecimentoController.class,
            FornecedorController.class,
            GrupoClienteController.class,
            GrupoClienteTabelaPrecoController.class,
            PessoaController.class,
            ProdutoCategoriaController.class,
            ProdutoController.class,
            TabelaPrecoController.class,
            TransportadoraController.class,
            VendedorController.class);

    private static final Set<String> LIVRES = Set.of();

    @Test
    void todaEscritaExigePermissao() {
        List<String> semPermissao = new ArrayList<>();
        for (Class<?> controller : CONTROLLERS) {
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping != null && !method.isAnnotationPresent(PreAuthorize.class)
                        && !LIVRES.contains(method.getName())
                        && !Arrays.asList(mapping.method()).contains(RequestMethod.GET)) {
                    semPermissao.add(controller.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertThat(semPermissao).isEmpty();
    }
}
