package br.org.edu.ifrn.carros.auth;

import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AutenticacaoIT extends BaseIntegrationTest {

    private ResultActions postJson(String url, String token, Object corpo) throws Exception {
        var req = post(url).contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsString(corpo));
        if (token != null) req.header("Authorization", token);
        return mvc.perform(req);
    }

    private ResultActions postJson(String url, Object corpo) throws Exception {
        return postJson(url, null, corpo);
    }

    @Test
    @DisplayName("cadastro valido cria cliente e nao devolve a senha")
    void cadastroValido() throws Exception {
        postJson("/auth/register", Map.of("nome", "Maria Silva", "email", "maria@teste.local", "senha", "senha12345"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("CLIENT"))
                .andExpect(jsonPath("$.senha").doesNotExist());
        assertThat(usuarios.findByEmailIgnoreCase("maria@teste.local")).isPresent();
    }

    @Test
    @DisplayName("cadastro publico ignora perfil enviado e cria sempre CLIENT")
    void cadastroIgnoraPerfil() throws Exception {
        postJson("/auth/register", Map.of("nome", "Hacker", "email", "hacker@teste.local", "senha", "senha12345", "perfil", "ADMIN"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.perfil").value("CLIENT"));
    }

    @Test
    @DisplayName("cadastro com dados invalidos retorna 400")
    void cadastroInvalido() throws Exception {
        postJson("/auth/register", Map.of("nome", "", "email", "x@teste.local", "senha", "senha12345")).andExpect(status().isBadRequest());
        postJson("/auth/register", Map.of("nome", "Ana", "email", "email-invalido", "senha", "senha12345")).andExpect(status().isBadRequest());
        postJson("/auth/register", Map.of("nome", "Ana", "email", "ana@teste.local", "senha", "curta")).andExpect(status().isBadRequest());
        assertThat(usuarios.count()).isZero();
    }

    @Test
    @DisplayName("cadastro com e-mail duplicado retorna 409 (mesmo mudando maiusculas)")
    void cadastroDuplicado() throws Exception {
        Map<String, String> dados = Map.of("nome", "Ana", "email", "ana@teste.local", "senha", "senha12345");
        postJson("/auth/register", dados).andExpect(status().isCreated());
        postJson("/auth/register", dados).andExpect(status().isConflict());
        postJson("/auth/register", Map.of("nome", "Ana", "email", "ANA@teste.local", "senha", "senha12345")).andExpect(status().isConflict());
        assertThat(usuarios.count()).isEqualTo(1);
    }

    @Test
    @DisplayName("login valido devolve token que funciona em /auth/me")
    void loginValido() throws Exception {
        Usuario u = criarUsuario(Perfil.CLIENT);
        MvcResult r = postJson("/auth/login", Map.of("email", u.getEmail(), "senha", SENHA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andReturn();
        JsonNode corpo = json.readTree(r.getResponse().getContentAsString());
        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + corpo.get("token").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(u.getEmail()))
                .andExpect(jsonPath("$.senha").doesNotExist());
    }

    @Test
    @DisplayName("login com senha incorreta retorna 401")
    void loginSenhaIncorreta() throws Exception {
        Usuario u = criarUsuario(Perfil.CLIENT);
        postJson("/auth/login", Map.of("email", u.getEmail(), "senha", "senha-errada-123")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("login com usuario inexistente retorna 401 com a mesma mensagem")
    void loginUsuarioInexistente() throws Exception {
        postJson("/auth/login", Map.of("email", "ninguem@teste.local", "senha", SENHA))
                .andExpect(status().isUnauthorized())
                .andExpect(r -> assertThat(r.getResolvedException()).hasMessageContaining("Credenciais invalidas."));
    }

    @Test
    @DisplayName("login com campos vazios retorna 400")
    void loginCamposVazios() throws Exception {
        postJson("/auth/login", Map.of("email", "", "senha", "")).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("senha e guardada como hash BCrypt e nunca em texto puro")
    void senhaGuardadaComHash() throws Exception {
        postJson("/auth/register", Map.of("nome", "Ana", "email", "ana@teste.local", "senha", "senha12345")).andExpect(status().isCreated());
        String guardada = usuarios.findByEmailIgnoreCase("ana@teste.local").orElseThrow().getSenha();
        assertThat(guardada).isNotEqualTo("senha12345").startsWith("$2");
        assertThat(encoder.matches("senha12345", guardada)).isTrue();
    }

    @Test
    @DisplayName("acesso sem token a rota protegida retorna 401")
    void semToken() throws Exception {
        mvc.perform(get("/auth/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/usuarios")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token invalido retorna 401")
    void tokenInvalido() throws Exception {
        mvc.perform(get("/auth/me").header("Authorization", "Bearer isto.nao.e.um.token")).andExpect(status().isUnauthorized());
        mvc.perform(get("/auth/me").header("Authorization", "Bearer abc")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token adulterado (assinatura alterada) retorna 401")
    void tokenAdulterado() throws Exception {
        String token = tokenDe(criarUsuario(Perfil.CLIENT));
        String adulterado = token.substring(0, token.length() - 4) + (token.endsWith("AAAA") ? "BBBB" : "AAAA");
        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + adulterado)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token expirado retorna 401")
    void tokenExpirado() throws Exception {
        Usuario u = criarUsuario(Perfil.CLIENT);
        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + tokenExpirado(u))).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token de usuario que nao existe mais retorna 401")
    void tokenDeUsuarioRemovido() throws Exception {
        Usuario u = criarUsuario(Perfil.CLIENT);
        String token = tokenDe(u);
        usuarios.delete(u);
        mvc.perform(get("/auth/me").header("Authorization", "Bearer " + token)).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("permissoes: cliente nao acessa usuarios, vendas e contabilidade")
    void permissoesDoCliente() throws Exception {
        String cliente = bearer(criarUsuario(Perfil.CLIENT));
        mvc.perform(get("/usuarios").header("Authorization", cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/vendas").header("Authorization", cliente)).andExpect(status().isForbidden());
        mvc.perform(get("/contabilidade").header("Authorization", cliente)).andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("permissoes: vendedor e gerente acessam usuarios mas nao a contabilidade")
    void permissoesDeFuncionarios() throws Exception {
        for (Perfil perfil : new Perfil[]{Perfil.VENDEDOR, Perfil.GERENTE}) {
            String token = bearer(criarUsuario(perfil));
            mvc.perform(get("/usuarios").header("Authorization", token)).andExpect(status().isOk());
            mvc.perform(get("/contabilidade").header("Authorization", token)).andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("permissoes: administrador acessa a contabilidade")
    void permissoesDoAdmin() throws Exception {
        mvc.perform(get("/contabilidade").header("Authorization", bearer(criarUsuario(Perfil.ADMIN)))).andExpect(status().isOk());
    }

    @Test
    @DisplayName("vendedor so cria clientes; gerente nao cria administrador; admin cria qualquer perfil")
    void limitesDeCriacaoDeUsuarios() throws Exception {
        String vendedor = bearer(criarUsuario(Perfil.VENDEDOR));
        String gerente = bearer(criarUsuario(Perfil.GERENTE));
        String admin = bearer(criarUsuario(Perfil.ADMIN));
        postJson("/usuarios", vendedor, Map.of("nome", "Gerente Novo", "email", "g1@teste.local", "senha", "senha12345", "perfil", "GERENTE"))
                .andExpect(status().isForbidden());
        postJson("/usuarios", gerente, Map.of("nome", "Admin Novo", "email", "a1@teste.local", "senha", "senha12345", "perfil", "ADMIN"))
                .andExpect(status().isForbidden());
        postJson("/usuarios", admin, Map.of("nome", "Admin Novo", "email", "a2@teste.local", "senha", "senha12345", "perfil", "ADMIN"))
                .andExpect(status().isCreated());
    }
}
