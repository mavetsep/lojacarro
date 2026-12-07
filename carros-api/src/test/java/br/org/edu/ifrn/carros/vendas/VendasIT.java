package br.org.edu.ifrn.carros.vendas;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class VendasIT extends BaseIntegrationTest {

    private String corpo(Carro carro, Usuario cliente) {
        return "{\"carroId\":" + carro.getId() + ",\"usuarioId\":" + cliente.getId() + ",\"valor\":50000.00}";
    }

    @Test
    @DisplayName("registrar uma venda marca o carro como VENDIDO e some do catalogo publico")
    void vendaMarcaCarroComoVendido() throws Exception {
        Usuario admin = criarUsuario(Perfil.ADMIN);
        Usuario cliente = criarUsuario(Perfil.CLIENT);
        Carro carro = criarCarro();

        mvc.perform(post("/vendas").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo(carro, cliente)))
                .andExpect(status().isCreated());

        assertThat(carros.findById(carro.getId()).orElseThrow().getStatus()).isEqualTo(StatusCarro.VENDIDO);
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/carros/" + carro.getId()))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("o mesmo carro nao pode ser vendido duas vezes (409)")
    void naoVendeDuasVezes() throws Exception {
        Usuario admin = criarUsuario(Perfil.ADMIN);
        Usuario cliente = criarUsuario(Perfil.CLIENT);
        Carro carro = criarCarro();
        mvc.perform(post("/vendas").header("Authorization", bearer(admin))
                .contentType(MediaType.APPLICATION_JSON).content(corpo(carro, cliente))).andExpect(status().isCreated());

        mvc.perform(post("/vendas").header("Authorization", bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON).content(corpo(carro, cliente)))
                .andExpect(status().isConflict());
        assertThat(vendas.count()).isEqualTo(1);
    }
}
