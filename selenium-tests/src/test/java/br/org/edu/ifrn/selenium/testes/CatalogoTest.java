package br.org.edu.ifrn.selenium.testes;

import br.org.edu.ifrn.selenium.suporte.BaseSeleniumTest;
import br.org.edu.ifrn.selenium.suporte.Imagens;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.Select;

import java.awt.Color;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogoTest extends BaseSeleniumTest {

    @Test
    @DisplayName("pagina inicial carrega para o visitante")
    void paginaInicialCarrega() {
        abrir(null);
        assertEquals("LojaCarro", driver.getTitle());
        espera.until(d -> textoDaPagina().contains("Bem-vindo à LojaCarro."));
        esperarVisivel("btn-entrar");
        assertTrue(textoDaPagina().contains("Veículos em destaque"));
    }

    @Test
    @DisplayName("listagem mostra os veiculos cadastrados")
    void listagemDosVeiculos() {
        String sufixo = unico();
        String token = api.tokenAdmin();
        api.criarCarro(token, "MarcaA", "Alfa" + sufixo, 2021, 50000);
        api.criarCarro(token, "MarcaB", "Beta" + sufixo, 2022, 60000);
        api.criarCarro(token, "MarcaC", "Gama" + sufixo, 2023, 70000);
        abrir("carros");
        buscarVeiculo(sufixo);
        espera.until(d -> todos("car-card").size() == 3);
        assertTrue(cartaoDoVeiculo("Alfa" + sufixo).getText().contains("MarcaA"));
        assertTrue(cartaoDoVeiculo("Beta" + sufixo).getText().contains("R$"));
    }

    @Test
    @DisplayName("detalhes do veiculo mostram dados e o botao de agendar")
    void detalhesDoVeiculo() {
        String modelo = "Detalhe" + unico();
        api.criarCarro(api.tokenAdmin(), "Toyota", modelo, 2020, 88000);
        abrir("carros");
        buscarVeiculo(modelo);
        clicar(cartaoDoVeiculo(modelo).findElement(id("car-detalhes")));
        WebElement detalhe = esperarVisivel("detalhe-veiculo");
        assertTrue(detalhe.getText().contains("Toyota " + modelo));
        assertTrue(detalhe.getText().contains("88.000"));
        assertTrue(detalhe.getText().contains("Carro criado para teste automatizado"));
        assertTrue(existe("detalhe-agendar"));
    }

    @Test
    @DisplayName("a foto do veiculo carrega na listagem")
    void fotosCarregam() {
        String modelo = "Foto" + unico();
        String token = api.tokenAdmin();
        long id = api.criarCarro(token, "Fiat", modelo, 2022, 45000);
        assertEquals(200, api.enviarFoto(token, id, Imagens.png(120, 80, Color.RED), "image/png").status());
        abrir("carros");
        buscarVeiculo(modelo);
        WebElement imagem = cartaoDoVeiculo(modelo).findElement(By.tagName("img"));
        espera.until(d -> Boolean.TRUE.equals(((JavascriptExecutor) driver)
                .executeScript("return arguments[0].complete && arguments[0].naturalWidth > 0", imagem)));
    }

    @Test
    @DisplayName("veiculo sem foto mostra o icone padrao em vez de imagem quebrada")
    void veiculoSemFoto() {
        String modelo = "SemFoto" + unico();
        api.criarCarro(api.tokenAdmin(), "Fiat", modelo, 2022, 45000);
        abrir("carros");
        buscarVeiculo(modelo);
        assertTrue(cartaoDoVeiculo(modelo).findElements(By.tagName("img")).isEmpty());
    }

    @Test
    @DisplayName("filtros: a busca por texto reduz a lista e o filtro de status funciona")
    void filtrosFuncionam() {
        String sufixo = unico();
        String token = api.tokenAdmin();
        api.criarCarro(token, "Chevrolet", "Onix" + sufixo, 2021, 50000);
        api.criarCarro(token, "Chevrolet", "Prisma" + sufixo, 2019, 40000);
        abrir("carros");
        buscarVeiculo("Chevrolet");
        espera.until(d -> cartaoDoVeiculo("Onix" + sufixo) != null && cartaoDoVeiculo("Prisma" + sufixo) != null);

        preencher("busca-veiculos", "Prisma" + sufixo);
        espera.until(d -> todos("car-card").size() == 1);
        assertTrue(cartaoDoVeiculo("Prisma" + sufixo).getText().contains("2019"));

        // visitante so tem as opcoes "Todos" e "Disponiveis"
        Select status = new Select(esperarVisivel("filtro-status"));
        assertEquals(2, status.getOptions().size());
        status.selectByValue("DISPONIVEL");
        assertEquals(1, todos("car-card").size());
    }

    @Test
    @DisplayName("filtro por status mostra vendidos para quem e funcionario")
    void filtroDeStatusParaFuncionario() {
        String modelo = "Vendido" + unico();
        String token = api.tokenAdmin();
        long id = api.criarCarro(token, "Ford", modelo, 2018, 30000);
        assertEquals(200, api.alterarStatusCarro(token, id, "VENDIDO").status());
        entrarComToken(br.org.edu.ifrn.selenium.suporte.Configuracao.ADMIN_EMAIL,
                br.org.edu.ifrn.selenium.suporte.Configuracao.ADMIN_SENHA, "carros");
        preencher("busca-veiculos", modelo);
        escolher("filtro-status", "VENDIDO");
        espera.until(d -> todos("car-card").size() == 1);
        escolher("filtro-status", "DISPONIVEL");
        espera.until(d -> todos("car-card").isEmpty());
        assertTrue(existe("vazio"));
    }

    @Test
    @DisplayName("busca sem resultado mostra a mensagem de lista vazia")
    void resultadoVazio() {
        abrir("carros");
        buscarVeiculo("modelo-que-nao-existe-" + unico());
        espera.until(d -> existe("vazio"));
        assertEquals(0, todos("car-card").size());
        assertTrue(textoDaPagina().contains("Nenhum veículo com esses filtros."));
    }

    @Test
    @DisplayName("navegacao entre paginas pelo menu e pelo botao voltar do navegador")
    void navegacaoEntrePaginas() {
        abrir("inicio");
        esperarVisivel("nav-carros");
        abrirPagina("carros");
        esperarVisivel("busca-veiculos");
        abrirPagina("inicio");
        espera.until(d -> textoDaPagina().contains("Bem-vindo à LojaCarro."));
        driver.navigate().back();
        espera.until(d -> existe("busca-veiculos"));
        assertEquals("#/carros", hashAtual());
        assertFalse(existe("nav-testes"), "visitante nao tem o link de test-drives");
    }
}
