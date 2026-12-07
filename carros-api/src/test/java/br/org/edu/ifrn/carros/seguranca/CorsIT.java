package br.org.edu.ifrn.carros.seguranca;

import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** CORS: so a origem configurada (localhost:5173 no perfil de teste) pode chamar a API pelo navegador. */
class CorsIT extends BaseIntegrationTest {
    private static final String PERMITIDA = "http://localhost:5173";
    private static final String DESCONHECIDA = "http://site-malicioso.example";

    @Test
    @DisplayName("preflight de origem permitida libera POST com Authorization e Content-Type")
    void preflightDaOrigemPermitida() throws Exception {
        mvc.perform(options("/test-drives")
                        .header("Origin", PERMITIDA)
                        .header("Access-Control-Request-Method", "POST")
                        .header("Access-Control-Request-Headers", "authorization,content-type"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", PERMITIDA))
                .andExpect(header().string("Access-Control-Allow-Headers", org.hamcrest.Matchers.containsStringIgnoringCase("Authorization")));
    }

    @Test
    @DisplayName("preflight de origem nao autorizada e recusado (403) e sem cabecalho de liberacao")
    void preflightDeOrigemDesconhecida() throws Exception {
        var resposta = mvc.perform(options("/carros")
                        .header("Origin", DESCONHECIDA)
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andReturn().getResponse();
        assertThat(resposta.getHeader("Access-Control-Allow-Origin")).isNull();
    }

    @Test
    @DisplayName("requisicao real de origem nao autorizada nao recebe o cabecalho Access-Control-Allow-Origin")
    void requisicaoDeOrigemDesconhecida() throws Exception {
        var resposta = mvc.perform(get("/carros").header("Origin", DESCONHECIDA)).andReturn().getResponse();
        assertThat(resposta.getHeader("Access-Control-Allow-Origin")).isNull();
    }

    @Test
    @DisplayName("CORS nao substitui autenticacao: origem permitida sem token continua recebendo 401")
    void corsNaoSubstituiAutenticacao() throws Exception {
        mvc.perform(get("/test-drives/meus").header("Origin", PERMITIDA))
                .andExpect(status().isUnauthorized());
    }
}
