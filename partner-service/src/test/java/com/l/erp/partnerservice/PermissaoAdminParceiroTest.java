package com.l.erp.partnerservice;

import com.l.erp.partnerservice.api.controllers.PartnerController;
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

class PermissaoAdminParceiroTest {

    private static final List<Class<?>> CONTROLLERS = List.of(
            PartnerController.class);

    private static final Set<String> LIVRES = Set.of("save", "consultarCnpj", "getDashboard", "findMe", "enviarConvite", "listarConvites", "getClienteDetalhe", "getAssinatura", "iniciarFollowup", "getPayoutInfo", "updatePayoutInfo", "getComissoes", "reenviarConvite");

    @Test
    void rotaAdministrativaExigePermissao() {
        List<String> semPermissao = new ArrayList<>();
        for (Class<?> controller : CONTROLLERS) {
            for (Method method : controller.getDeclaredMethods()) {
                RequestMapping mapping = AnnotatedElementUtils.findMergedAnnotation(method, RequestMapping.class);
                if (mapping != null && !method.isAnnotationPresent(PreAuthorize.class)
                        && !LIVRES.contains(method.getName())
                        && mapping.method().length > 0) {
                    semPermissao.add(controller.getSimpleName() + "." + method.getName());
                }
            }
        }
        assertThat(semPermissao).isEmpty();
    }
}
