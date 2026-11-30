package br.org.edu.ifrn.selenium.testes;

import br.org.edu.ifrn.selenium.suporte.BaseSeleniumTest;
import br.org.edu.ifrn.selenium.suporte.Configuracao;
import br.org.edu.ifrn.selenium.suporte.Imagens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;

import java.awt.Color;
import java.util.Arrays;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GerenciamentoVeiculosTest extends BaseSeleniumTest {

    private void entrarComoAdmin() {
        entrarComToken(Configuracao.ADMIN_EMAIL, Configuracao.ADMIN_SENHA, "carros");
    }

    private void preencherFormulario(String marca, String modelo) {
        preencher("car-marca", marca);
        preencher("car-modelo", modelo);
        preencher("car-anoFabricacao", "2021");
        preencher("car-anoModelo", "2022");
        preencher("car-cor", "Azul");
        preencher("car-quilometragem", "15000");
        preencher("car-preco", "75000");
    }

    private void esperarImagemCarregada(WebElement imagem) {
        espera.until(d -> Boolean.TRUE.equals(((JavascriptExecutor) driver)
                .executeScript("return arguments[0].complete && arguments[0].naturalWidth > 0", imagem)));
    }

    @Test
    @DisplayName("administrador cadastra um veiculo e ele aparece na listagem")
    void cadastroDeVeiculo() {
        String modelo = "Novo" + unico();
        entrarComoAdmin();
        clicar("btn-novo-veiculo");
        preencherFormulario("Renault", modelo);
        clicar("car-salvar");
        esperarToastContendo("Veículo salvo com sucesso");
        buscarVeiculo(modelo);
        assertTrue(cartaoDoVeiculo(modelo).getText().contains("Renault"));
    }

    @Test
    @DisplayName("administrador edita um veiculo e a listagem mostra o novo valor")
    void edicaoDeVeiculo() {
        String modelo = "Editar" + unico();
        api.criarCarro(api.tokenAdmin(), "Nissan", modelo, 2020, 50000);
        entrarComoAdmin();
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-editar")));
        String novoModelo = modelo + "X";
        preencher("car-modelo", novoModelo);
        preencher("car-preco", "99000");
        clicar("car-salvar");
        esperarToastContendo("Veículo salvo com sucesso");
        buscarVeiculo(novoModelo);
        assertTrue(cartaoDoVeiculo(novoModelo).getText().contains("99.000"));
    }

    @Test
    @DisplayName("administrador exclui um veiculo e ele some da listagem")
    void exclusaoDeVeiculo() {
        String modelo = "Excluir" + unico();
        api.criarCarro(api.tokenAdmin(), "Kia", modelo, 2020, 50000);
        entrarComoAdmin();
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-excluir")));
        clicar("confirmar-exclusao");
        esperarToastContendo("Veículo excluído");
        esperarSemCartao(modelo);
        driver.navigate().refresh();
        buscarVeiculo(modelo);
        espera.until(d -> existe("vazio"));
    }

    @Test
    @DisplayName("upload de foto ao cadastrar um veiculo")
    void uploadDeFoto() {
        String modelo = "ComFoto" + unico();
        entrarComoAdmin();
        clicar("btn-novo-veiculo");
        preencherFormulario("Peugeot", modelo);
        esperarVisivel("car-foto").sendKeys(Imagens.png(200, 120, Color.BLUE).toString());
        clicar("car-salvar");
        esperarToastContendo("Veículo salvo com sucesso");
        buscarVeiculo(modelo);
        esperarImagemCarregada(cartaoDoVeiculo(modelo).findElement(By.tagName("img")));
    }

    @Test
    @DisplayName("substituicao de foto troca a imagem guardada no servidor")
    void substituicaoDeFoto() {
        String modelo = "TrocaFoto" + unico();
        String token = api.tokenAdmin();
        long id = api.criarCarro(token, "Hyundai", modelo, 2021, 62000);
        assertEquals(200, api.enviarFoto(token, id, Imagens.png(100, 60, Color.GREEN), "image/png").status());
        byte[] antes = api.baixarFoto(id);

        entrarComoAdmin();
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-editar")));
        assertTrue(esperarVisivel("car-foto").isDisplayed());
        assertTrue(textoDaPagina().contains("A foto atual será mantida"));
        driver.findElement(id("car-foto")).sendKeys(Imagens.png(300, 200, Color.ORANGE).toString());
        clicar("car-salvar");
        esperarToastContendo("Veículo salvo com sucesso");

        byte[] depois = api.baixarFoto(id);
        assertFalse(Arrays.equals(antes, depois), "a foto guardada deve ser a nova");
        buscarVeiculo(modelo);
        esperarImagemCarregada(cartaoDoVeiculo(modelo).findElement(By.tagName("img")));
    }

    @Test
    @DisplayName("formulario de veiculo exige os campos obrigatorios")
    void validacaoDoFormulario() {
        entrarComoAdmin();
        clicar("btn-novo-veiculo");
        esperarVisivel("car-marca");
        assertFalse(campoValido("car-marca"));
        assertFalse(campoValido("car-modelo"));
        assertFalse(campoValido("car-cor"));
        assertFalse(campoValido("car-preco"));
        clicar("car-salvar");
        assertTrue(existe("car-marca"), "o formulario deve continuar aberto");
        assertFalse(textoDaPagina().contains("Veículo salvo"));
    }

    @Test
    @DisplayName("formulario recusa foto com formato invalido")
    void validacaoDaFoto() {
        entrarComoAdmin();
        clicar("btn-novo-veiculo");
        esperarVisivel("car-foto").sendKeys(Imagens.arquivoTxt().toString());
        // a tela confere o tipo antes de enviar; arquivos .txt nao tem tipo de imagem
        assertNotNull(esperarVisivel("car-erro-foto"));
        assertTrue(esperarVisivel("car-erro-foto").getText().contains("JPG, PNG ou WebP"));
        assertFalse(driver.findElement(id("car-salvar")).isEnabled());
    }

    @Test
    @DisplayName("servidor recusa arquivo .png que na verdade nao e imagem e o veiculo e salvo sem foto")
    void servidorRecusaImagemFalsa() {
        String modelo = "Falso" + unico();
        entrarComoAdmin();
        clicar("btn-novo-veiculo");
        preencherFormulario("Jeep", modelo);
        esperarVisivel("car-foto").sendKeys(Imagens.textoComoImagem().toString());
        clicar("car-salvar");
        esperarToastContendo("a foto falhou");
        buscarVeiculo(modelo);
        assertTrue(cartaoDoVeiculo(modelo).findElements(By.tagName("img")).isEmpty());
    }

    @Test
    @DisplayName("cliente nao ve as operacoes administrativas de veiculos")
    void clienteNaoVeOperacoesAdministrativas() {
        String modelo = "SoVer" + unico();
        api.criarCarro(api.tokenAdmin(), "Volkswagen", modelo, 2020, 50000);
        String email = novoEmail();
        api.registrarCliente("Cliente Curioso", email, Configuracao.SENHA_PADRAO);
        entrarComToken(email, Configuracao.SENHA_PADRAO, "carros");
        buscarVeiculo(modelo);
        cartaoDoVeiculo(modelo);
        assertFalse(existe("btn-novo-veiculo"));
        assertFalse(existe("car-editar"));
        assertFalse(existe("car-excluir"));
        assertFalse(existe("nav-usuarios"));
        assertFalse(existe("nav-vendas"));
        assertFalse(existe("nav-financeiro"));
    }

    @Test
    @DisplayName("cliente que digita o endereco de uma pagina administrativa e levado para o inicio")
    void clienteNaoAcessaPaginaAdministrativaPeloEndereco() {
        String email = novoEmail();
        api.registrarCliente("Cliente Curioso", email, Configuracao.SENHA_PADRAO);
        entrarComToken(email, Configuracao.SENHA_PADRAO, "inicio");
        abrir("usuarios");
        esperarToastContendo("não tem permissão");
        espera.until(d -> hashAtual().equals("#/inicio"));
        assertFalse(textoDaPagina().contains("Contas cadastradas"));
    }

    @Test
    @DisplayName("a API recusa o cliente que tenta cadastrar ou excluir veiculos direto, sem a tela")
    void apiBloqueiaClienteAdministrando() {
        String email = novoEmail();
        api.registrarCliente("Cliente Esperto", email, Configuracao.SENHA_PADRAO);
        String tokenCliente = api.login(email, Configuracao.SENHA_PADRAO);
        long id = api.criarCarro(api.tokenAdmin(), "Fiat", "Intocavel" + unico(), 2021, 40000);
        assertEquals(403, api.enviar("DELETE", "/carros/" + id, tokenCliente, null).status());
        assertEquals(403, api.enviar("POST", "/carros", tokenCliente, "{}").status());
        assertEquals(401, api.enviar("DELETE", "/carros/" + id, null, null).status());
        assertEquals(200, api.enviar("GET", "/carros/" + id, null, null).status());
    }
}
