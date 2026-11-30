package br.org.edu.ifrn.carros.carros;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VeiculosIT extends BaseIntegrationTest {
    private String admin;
    private String vendedor;
    private String cliente;

    @BeforeEach
    void tokens() {
        admin = bearer(criarUsuario(Perfil.ADMIN));
        vendedor = bearer(criarUsuario(Perfil.VENDEDOR));
        cliente = bearer(criarUsuario(Perfil.CLIENT));
    }

    private Map<String, Object> dadosValidos() {
        Map<String, Object> m = new HashMap<>();
        m.put("marca", "Honda");
        m.put("modelo", "Civic");
        m.put("anoFabricacao", 2021);
        m.put("anoModelo", 2022);
        m.put("cor", "Preto");
        m.put("quilometragem", 15000);
        m.put("combustivel", "FLEX");
        m.put("cambio", "AUTOMATICO");
        m.put("preco", 120000.50);
        m.put("descricao", "Completo");
        return m;
    }

    private ResultActions enviar(MockHttpServletRequestBuilder req, String token, Object corpo) throws Exception {
        if (token != null) req.header("Authorization", token);
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo)));
    }

    @Test
    @DisplayName("funcionario cadastra veiculo e ele fica DISPONIVEL")
    void cadastro() throws Exception {
        enviar(post("/carros"), vendedor, dadosValidos())
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DISPONIVEL"))
                .andExpect(jsonPath("$.marca").value("Honda"));
        assertThat(carros.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("cadastro sem campos obrigatorios ou com valores invalidos retorna 400")
    void cadastroInvalido() throws Exception {
        Map<String, Object> semMarca = dadosValidos();
        semMarca.put("marca", "");
        enviar(post("/carros"), admin, semMarca).andExpect(status().isBadRequest());
        Map<String, Object> semPreco = dadosValidos();
        semPreco.remove("preco");
        enviar(post("/carros"), admin, semPreco).andExpect(status().isBadRequest());
        Map<String, Object> precoNegativo = dadosValidos();
        precoNegativo.put("preco", -1);
        enviar(post("/carros"), admin, precoNegativo).andExpect(status().isBadRequest());
        Map<String, Object> anoIncoerente = dadosValidos();
        anoIncoerente.put("anoModelo", 2030);
        enviar(post("/carros"), admin, anoIncoerente).andExpect(status().isBadRequest());
        assertThat(carros.count()).isZero();
    }

    @Test
    @DisplayName("visitante e cliente nao cadastram, editam, alteram status nem excluem")
    void bloqueioSemAutorizacao() throws Exception {
        Carro c = criarCarro();
        enviar(post("/carros"), null, dadosValidos()).andExpect(status().isUnauthorized());
        enviar(post("/carros"), cliente, dadosValidos()).andExpect(status().isForbidden());
        enviar(put("/carros/" + c.getId()), null, dadosValidos()).andExpect(status().isUnauthorized());
        enviar(put("/carros/" + c.getId()), cliente, dadosValidos()).andExpect(status().isForbidden());
        enviar(patch("/carros/" + c.getId() + "/status"), cliente, Map.of("status", "VENDIDO")).andExpect(status().isForbidden());
        mvc.perform(delete("/carros/" + c.getId())).andExpect(status().isUnauthorized());
        mvc.perform(delete("/carros/" + c.getId()).header("Authorization", cliente)).andExpect(status().isForbidden());
        assertThat(carros.findById(c.getId()).orElseThrow().isExcluido()).isFalse();
    }

    @Test
    @DisplayName("listagem e consulta por ID sao publicas")
    void listagemEConsulta() throws Exception {
        Carro c = criarCarro();
        mvc.perform(get("/carros")).andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/carros/" + c.getId())).andExpect(status().isOk()).andExpect(jsonPath("$.modelo").value("Argo"));
    }

    @Test
    @DisplayName("consulta de veiculo inexistente retorna 404")
    void inexistente() throws Exception {
        mvc.perform(get("/carros/999999")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("filtros por marca, modelo, preco maximo e ano funcionam")
    void filtros() throws Exception {
        criarCarro("Fiat", "Argo", 2022, 55000);
        criarCarro("Honda", "Civic", 2018, 90000);
        criarCarro("Honda", "Fit", 2015, 40000);
        mvc.perform(get("/carros").param("marca", "honda")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/carros").param("modelo", "civ")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/carros").param("precoMax", "50000")).andExpect(jsonPath("$.length()").value(1)).andExpect(jsonPath("$[0].modelo").value("Fit"));
        mvc.perform(get("/carros").param("anoMin", "2018")).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/carros").param("marca", "Tesla")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("filtro de modelo trata % como texto, nao como curinga")
    void filtroNaoUsaCuringa() throws Exception {
        criarCarro();
        mvc.perform(get("/carros").param("modelo", "%")).andExpect(jsonPath("$.length()").value(0));
    }

    @Test
    @DisplayName("visitante ve so disponiveis; administrador ve todos e pode filtrar por status")
    void visibilidadePorStatus() throws Exception {
        criarCarro();
        Carro vendido = criarCarro("Ford", "Ka", 2019, 30000);
        vendido.alterarStatus(StatusCarro.VENDIDO);
        carros.save(vendido);
        mvc.perform(get("/carros")).andExpect(jsonPath("$.length()").value(1));
        mvc.perform(get("/carros/" + vendido.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/carros").header("Authorization", admin)).andExpect(jsonPath("$.length()").value(2));
        mvc.perform(get("/carros").header("Authorization", admin).param("status", "VENDIDO")).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    @DisplayName("atualizacao altera os dados do veiculo")
    void atualizacao() throws Exception {
        Carro c = criarCarro();
        Map<String, Object> dados = dadosValidos();
        dados.put("cor", "Vermelho");
        enviar(put("/carros/" + c.getId()), vendedor, dados)
                .andExpect(status().isOk()).andExpect(jsonPath("$.cor").value("Vermelho"));
        assertThat(carros.findById(c.getId()).orElseThrow().getCor()).isEqualTo("Vermelho");
        enviar(put("/carros/999999"), admin, dados).andExpect(status().isNotFound());
        Map<String, Object> invalido = dadosValidos();
        invalido.put("modelo", "");
        enviar(put("/carros/" + c.getId()), admin, invalido).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("exclusao e logica: some da listagem mas o registro continua no banco")
    void exclusaoLogica() throws Exception {
        Carro c = criarCarro();
        mvc.perform(delete("/carros/" + c.getId()).header("Authorization", admin)).andExpect(status().isNoContent());
        mvc.perform(get("/carros/" + c.getId())).andExpect(status().isNotFound());
        mvc.perform(get("/carros")).andExpect(jsonPath("$.length()").value(0));
        assertThat(carros.findById(c.getId()).orElseThrow().isExcluido()).isTrue();
        mvc.perform(delete("/carros/" + c.getId()).header("Authorization", admin)).andExpect(status().isNotFound());
    }
}
