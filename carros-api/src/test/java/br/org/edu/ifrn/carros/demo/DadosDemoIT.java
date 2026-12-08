package br.org.edu.ifrn.carros.demo;

import br.org.edu.ifrn.carros.config.UsuariosDemoInicializador;
import br.org.edu.ifrn.carros.config.VeiculosDemoInicializador;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.TestPropertySource;

import java.nio.file.Files;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Dados de demonstracao: usuarios e veiculos criados no inicio, sem duplicar nem sobrescrever nada. */
@TestPropertySource(properties = {
        "app.demo.users.enabled=true", "app.demo.users.password=senha-demo-teste", "app.demo.cars.enabled=true"})
class DadosDemoIT extends BaseIntegrationTest {
    private static final String SENHA_DEMO = "senha-demo-teste";

    @Autowired UsuariosDemoInicializador usuariosDemo;
    @Autowired VeiculosDemoInicializador veiculosDemo;

    private String tokenPorLogin(String email) throws Exception {
        String corpo = mvc.perform(post("/auth/login").contentType(APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", email, "senha", SENHA_DEMO))))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        return "Bearer " + json.readTree(corpo).get("token").asText();
    }

    // ---------------- usuarios ----------------

    @Test
    @DisplayName("cria os quatro usuarios com o perfil certo e senha em BCrypt")
    void criaOsQuatroUsuarios() throws Exception {
        usuariosDemo.run(null);

        Map<String, Perfil> esperado = Map.of("paulo@lojacarro.com", Perfil.ADMIN, "lucas@lojacarro.com", Perfil.GERENTE,
                "brunno@lojacarro.com", Perfil.VENDEDOR, "emanuel@lojacarro.com", Perfil.CLIENT);
        assertThat(usuarios.count()).isEqualTo(4);
        for (var e : esperado.entrySet()) {
            Usuario u = usuarios.findByEmailIgnoreCase(e.getKey()).orElseThrow();
            assertThat(u.getPerfil()).isEqualTo(e.getValue());
            assertThat(u.getSenha()).startsWith("$2").isNotEqualTo(SENHA_DEMO);
            assertThat(encoder.matches(SENHA_DEMO, u.getSenha())).isTrue();
            tokenPorLogin(e.getKey());   // o login real funciona para os quatro
        }
        assertThat(usuarios.findByEmailIgnoreCase("lucas@lojacarro.com").orElseThrow().getNome()).isEqualTo("Lucas");
    }

    @Test
    @DisplayName("permissoes de cada perfil: ADMIN, GERENTE, VENDEDOR e CLIENT")
    void permissoesPorPerfil() throws Exception {
        usuariosDemo.run(null);
        String admin = tokenPorLogin("paulo@lojacarro.com"), gerente = tokenPorLogin("lucas@lojacarro.com");
        String vendedor = tokenPorLogin("brunno@lojacarro.com"), cliente = tokenPorLogin("emanuel@lojacarro.com");

        for (String funcionario : List.of(admin, gerente, vendedor)) {
            mvc.perform(get("/usuarios").header("Authorization", funcionario)).andExpect(status().isOk());
            mvc.perform(get("/test-drives").header("Authorization", funcionario)).andExpect(status().isOk());
        }
        mvc.perform(get("/contabilidade").header("Authorization", admin)).andExpect(status().isOk());
        mvc.perform(get("/contabilidade").header("Authorization", gerente)).andExpect(status().isForbidden());
        mvc.perform(get("/contabilidade").header("Authorization", vendedor)).andExpect(status().isForbidden());
        mvc.perform(get("/usuarios").header("Authorization", cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/vendas").header("Authorization", cliente)).andExpect(status().isForbidden());
        mvc.perform(post("/carros").header("Authorization", cliente).contentType(APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/test-drives/meus").header("Authorization", cliente)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("conta que ja existe nao e alterada nem tem a senha redefinida; repetir nao duplica")
    void naoAlteraContaExistente() {
        Usuario existente = usuarios.save(new Usuario("Paulo Original", "paulo@lojacarro.com",
                encoder.encode("outra-senha-123"), Perfil.CLIENT));
        String hashAntes = existente.getSenha();

        usuariosDemo.run(null);
        usuariosDemo.run(null);

        assertThat(usuarios.count()).isEqualTo(4);
        Usuario depois = usuarios.findByEmailIgnoreCase("paulo@lojacarro.com").orElseThrow();
        assertThat(depois.getNome()).isEqualTo("Paulo Original");
        assertThat(depois.getPerfil()).isEqualTo(Perfil.CLIENT);
        assertThat(depois.getSenha()).isEqualTo(hashAntes);
    }

    // ---------------- veiculos ----------------

    @Test
    @DisplayName("cria os cinco veiculos DISPONIVEIS com foto copiada do JAR para o diretorio de uploads")
    void criaOsCincoVeiculosComFotos() throws Exception {
        veiculosDemo.run(null);

        List<Carro> lista = carros.findAll();
        assertThat(lista).hasSize(5);
        assertThat(lista).extracting(Carro::getModelo)
                .containsExactlyInAnyOrder("208", "Corsa Classic", "Sentra", "Corolla", "Focus Hatch");
        Map<String, String> preco = Map.of("208", "35900", "Corsa Classic", "24900", "Sentra", "34900",
                "Corolla", "109900", "Focus Hatch", "65900");
        Map<String, Integer> ano = Map.of("208", 2014, "Corsa Classic", 2012, "Sentra", 2012, "Corolla", 2020, "Focus Hatch", 2018);
        for (Carro c : lista) {
            assertThat(c.getStatus()).isEqualTo(StatusCarro.DISPONIVEL);
            assertThat(c.getPreco()).isEqualByComparingTo(preco.get(c.getModelo()));
            assertThat(c.getAnoFabricacao()).isEqualTo(ano.get(c.getModelo()));
            assertThat(c.getCor()).isNotBlank();
            assertThat(c.getQuilometragem()).isPositive();
            assertThat(c.getDescricao()).isNotBlank();
            // a foto foi gravada como arquivo no diretorio de uploads (nunca no banco)
            assertThat(Files.size(pastaDeUploads().resolve(c.getFotoPrincipal()))).isGreaterThan(10_000);
            mvc.perform(get("/carros/" + c.getId() + "/foto")).andExpect(status().isOk())
                    .andExpect(content().contentType("image/jpeg"));
        }
        assertThat(lista).extracting(Carro::getMarca)
                .containsExactlyInAnyOrder("Peugeot", "Chevrolet", "Nissan", "Toyota", "Ford");
    }

    @Test
    @DisplayName("repetir nao duplica, nao recria excluido, nao desfaz venda e nao troca foto alterada")
    void naoDuplicaNemSobrescreve() {
        veiculosDemo.run(null);
        List<Carro> inicial = carros.findAll();
        Carro vendido = inicial.stream().filter(c -> c.getModelo().equals("Corolla")).findFirst().orElseThrow();
        Carro excluido = inicial.stream().filter(c -> c.getModelo().equals("Sentra")).findFirst().orElseThrow();
        Carro comFotoNova = inicial.stream().filter(c -> c.getModelo().equals("208")).findFirst().orElseThrow();
        vendido.alterarStatus(StatusCarro.VENDIDO);
        excluido.excluirLogicamente();
        String fotoNova = "00000000-0000-0000-0000-000000000000.jpg";
        comFotoNova.definirFoto(fotoNova);
        carros.saveAll(List.of(vendido, excluido, comFotoNova));
        long arquivosAntes = contarArquivos();

        veiculosDemo.run(null);
        veiculosDemo.run(null);

        assertThat(carros.count()).isEqualTo(5);
        assertThat(carros.findById(vendido.getId()).orElseThrow().getStatus()).isEqualTo(StatusCarro.VENDIDO);
        assertThat(carros.findById(excluido.getId()).orElseThrow().isExcluido()).isTrue();
        assertThat(carros.findById(comFotoNova.getId()).orElseThrow().getFotoPrincipal()).isEqualTo(fotoNova);
        assertThat(contarArquivos()).isEqualTo(arquivosAntes);   // nenhuma foto copiada de novo
    }

    @Test
    @DisplayName("as cinco fotos de demonstracao existem dentro do JAR (resources/demo/fotos) e sao imagens validas")
    void fotosEstaoNosRecursos() throws Exception {
        for (String nome : List.of("classic.jpg", "corolla.jpg", "fordfous.jpg", "peugeot.jpg", "sentra.jpg")) {
            var recurso = new org.springframework.core.io.ClassPathResource("demo/fotos/" + nome);
            assertThat(recurso.exists()).as(nome).isTrue();
            byte[] bytes = recurso.getInputStream().readAllBytes();
            assertThat(bytes.length).isBetween(10_000, 5 * 1024 * 1024);
            assertThat(bytes[0] & 0xFF).isEqualTo(0xFF);   // assinatura JPEG
            assertThat(bytes[1] & 0xFF).isEqualTo(0xD8);
        }
    }

    private long contarArquivos() {
        try (var s = Files.list(pastaDeUploads())) {
            return s.count();
        } catch (java.io.IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
