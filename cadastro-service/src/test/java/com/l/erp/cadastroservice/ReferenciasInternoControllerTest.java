package com.l.erp.cadastroservice;

import com.l.erp.cadastroservice.api.controllers.ReferenciasInternoController;
import com.l.erp.cadastroservice.domain.Cliente;
import com.l.erp.cadastroservice.repository.ClienteRepository;
import com.l.erp.cadastroservice.repository.ProdutoRepository;
import com.l.erp.common.util.Constants;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReferenciasInternoController.class)
@AutoConfigureMockMvc(addFilters = false)
class ReferenciasInternoControllerTest {

    private static final String URL = "/api/v1/interno/referencias/validar";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ClienteRepository clienteRepository;

    @MockitoBean
    private ProdutoRepository produtoRepository;

    @Test
    void shouldRetornarSoOsIdsEncontradosNoTenant() throws Exception {
        UUID clienteId = UUID.randomUUID();
        Cliente cliente = new Cliente();
        cliente.setId(clienteId);
        cliente.setAtivo(false);
        when(clienteRepository.findAllByTenantIdAndIdIn(1L, List.of(clienteId))).thenReturn(List.of(cliente));

        mockMvc.perform(post(URL)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"clienteIds\":[\"" + clienteId + "\"]}")
                        .header(Constants.HEADER_TENANT_ID, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.clientes[0].id").value(clienteId.toString()))
                .andExpect(jsonPath("$.clientes[0].ativo").value(false))
                .andExpect(jsonPath("$.produtos").isEmpty());
    }

    @Test
    void shouldRejectSemTenantHeader() throws Exception {
        mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());
    }
}
