package br.org.edu.ifrn.selenium.testes;

import br.org.edu.ifrn.selenium.suporte.BaseSeleniumTest;
import br.org.edu.ifrn.selenium.suporte.Configuracao;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.JavascriptExecutor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AutenticacaoTest extends BaseSeleniumTest {

    private void abrirCadastro() {
        abrir("inicio");
        clicar("btn-entrar");
        clicar("auth-alternar");
        esperarVisivel("auth-nome");
    }

    private void preencherCadastro(String nome, String email, String senha) {
        preencher("auth-nome", nome);
        preencher("auth-email", email);
        preencher("auth-senha", senha);
    }

    @Test
    @DisplayName("cadastro de usuario com sucesso e login em seguida")
    void cadastroComSucesso() {
        String email = novoEmail();
        abrirCadastro();
        preencherCadastro("Maria Teste", email, Configuracao.SENHA_PADRAO);
        clicar("auth-enviar");

        esperarToastContendo("Conta criada");
        // depois do cadastro a tela volta para o login (sem o campo de nome)
        espera.until(d -> !existe("auth-nome"));
        preencher("auth-senha", Configuracao.SENHA_PADRAO);
        clicar("auth-enviar");
        espera.until(d -> esperarVisivel("usuario-nome").getText().equals("Maria Teste"));
    }

    @Test
    @DisplayName("cadastro com dados invalidos e bloqueado pelo formulario")
    void cadastroComDadosInvalidos() {
        abrirCadastro();
        preencherCadastro("Maria", "isto-nao-e-email", "curta");
        assertFalse(campoValido("auth-email"), "e-mail sem formato valido deve ser recusado");
        assertFalse(campoValido("auth-senha"), "senha com menos de 8 caracteres deve ser recusada");
        clicar("auth-enviar");
        // continua na tela de cadastro, sem ter criado conta
        assertTrue(existe("auth-nome"));
        assertFalse(existe("usuario-nome"));
    }

    @Test
    @DisplayName("cadastro rejeitado pela API (senha so com espacos) mostra a mensagem de erro")
    void cadastroRejeitadoPelaApi() {
        abrirCadastro();
        preencherCadastro("Maria", novoEmail(), "        ");
        clicar("auth-enviar");
        assertFalse(esperarVisivel("auth-erro").getText().isBlank());
        assertFalse(existe("usuario-nome"));
    }

    @Test
    @DisplayName("cadastro com e-mail duplicado mostra erro")
    void cadastroComEmailDuplicado() {
        String email = novoEmail();
        api.registrarCliente("Primeiro Usuario", email, Configuracao.SENHA_PADRAO);
        abrirCadastro();
        preencherCadastro("Segundo Usuario", email, Configuracao.SENHA_PADRAO);
        clicar("auth-enviar");
        assertTrue(esperarVisivel("auth-erro").getText().contains("E-mail ja cadastrado"));
    }

    @Test
    @DisplayName("login com credenciais validas mostra o nome do usuario")
    void loginComCredenciaisValidas() {
        String email = novoEmail();
        api.registrarCliente("Joao Silva", email, Configuracao.SENHA_PADRAO);
        entrarPelaTela(email, Configuracao.SENHA_PADRAO);
        assertEquals("Joao Silva", esperarVisivel("usuario-nome").getText());
        esperarToastContendo("Login realizado");
        assertFalse(existe("btn-entrar"));
    }

    @Test
    @DisplayName("login com senha incorreta mostra erro e nao autentica")
    void loginComCredenciaisInvalidas() {
        String email = novoEmail();
        api.registrarCliente("Joao Silva", email, Configuracao.SENHA_PADRAO);
        abrir("inicio");
        clicar("btn-entrar");
        preencher("auth-email", email);
        preencher("auth-senha", "senha-errada-999");
        clicar("auth-enviar");
        assertTrue(esperarVisivel("auth-erro").getText().contains("Credenciais invalidas"));
        assertFalse(existe("usuario-nome"));
        assertNull(tokenGuardado());
    }

    @Test
    @DisplayName("login com usuario inexistente mostra erro")
    void loginComUsuarioInexistente() {
        abrir("inicio");
        clicar("btn-entrar");
        preencher("auth-email", novoEmail());
        preencher("auth-senha", Configuracao.SENHA_PADRAO);
        clicar("auth-enviar");
        assertTrue(esperarVisivel("auth-erro").getText().contains("Credenciais invalidas"));
    }

    @Test
    @DisplayName("login com campos vazios e bloqueado pelo formulario")
    void loginComCamposVazios() {
        abrir("inicio");
        clicar("btn-entrar");
        esperarVisivel("auth-email");
        assertFalse(campoValido("auth-email"));
        assertFalse(campoValido("auth-senha"));
        clicar("auth-enviar");
        assertTrue(existe("auth-email"), "a tela de login deve continuar aberta");
        assertFalse(existe("usuario-nome"));
        assertNull(tokenGuardado());
    }

    @Test
    @DisplayName("logout volta para visitante e apaga o token do navegador")
    void logout() {
        String email = novoEmail();
        api.registrarCliente("Ana Logout", email, Configuracao.SENHA_PADRAO);
        entrarPelaTela(email, Configuracao.SENHA_PADRAO);
        assertEquals(true, tokenGuardado() != null);
        sair();
        assertFalse(existe("usuario-nome"));
        assertNull(tokenGuardado());
    }

    @Test
    @DisplayName("a autenticacao continua depois de atualizar a pagina")
    void persistenciaAoAtualizarAPagina() {
        String email = novoEmail();
        api.registrarCliente("Paula Persistente", email, Configuracao.SENHA_PADRAO);
        entrarPelaTela(email, Configuracao.SENHA_PADRAO);
        driver.navigate().refresh();
        espera.until(d -> esperarVisivel("usuario-nome").getText().equals("Paula Persistente"));
        assertFalse(existe("btn-entrar"));
    }

    @Test
    @DisplayName("paginas protegidas ficam bloqueadas depois do logout")
    void bloqueioDePaginasProtegidasAposLogout() {
        String email = novoEmail();
        api.registrarCliente("Carla Sai", email, Configuracao.SENHA_PADRAO);
        entrarPelaTela(email, Configuracao.SENHA_PADRAO);
        abrirPagina("testes");
        esperarVisivel("tabela-test-drives");

        sair();
        assertFalse(existe("tabela-test-drives"));
        assertFalse(existe("nav-testes"));

        // tentar voltar pelo endereco: pede login, nao mostra a pagina
        abrir("testes");
        esperarVisivel("auth-email");
        assertFalse(existe("tabela-test-drives"));
        assertEquals("#/login", hashAtual());
    }

    @Test
    @DisplayName("token invalido no navegador derruba a sessao e pede novo login")
    void tokenInvalidoNoNavegador() {
        abrir("inicio");
        esperarVisivel("btn-entrar");
        ((JavascriptExecutor) driver).executeScript("sessionStorage.setItem(arguments[0], 'token.invalido.qualquer')", TOKEN_KEY);
        abrir("testes");
        driver.navigate().refresh();
        esperarToastContendo("sessão expirou");
        esperarVisivel("btn-entrar");
        assertFalse(existe("tabela-test-drives"));
        assertNull(tokenGuardado());
    }
}
