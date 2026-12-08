package br.org.edu.ifrn.selenium.testes;

import br.org.edu.ifrn.selenium.suporte.BaseSeleniumTest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.time.Duration;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Validacao MANUAL da entrega (nao roda com "mvn test": o nome nao termina em Test/IT).
 * Use contra os JARs reais com os dados de demonstracao, em um banco novo:
 *   mvnw test -Dtest=EntregaDemoManual -Dfrontend.url=http://localhost:8080 -Dentrega.senha=SENHA_DE_DEMONSTRACAO
 */
class EntregaDemoManual extends BaseSeleniumTest {
    private static final String SENHA = System.getProperty("entrega.senha", "");

    private boolean imagemCarregada(WebElement imagem) {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver)
                .executeScript("return arguments[0].complete && arguments[0].naturalWidth > 0", imagem));
    }

    @Test
    @DisplayName("visitante ve os cinco veiculos de demonstracao com as fotos carregadas")
    void visitanteVeCincoVeiculosComFotos() {
        abrir("carros");
        espera.until(d -> todos("car-card").size() == 5);
        for (String modelo : List.of("208", "Corsa Classic", "Sentra", "Corolla", "Focus Hatch")) {
            WebElement cartao = cartaoDoVeiculo(modelo);
            WebElement img = cartao.findElement(By.tagName("img"));
            espera.until(d -> imagemCarregada(img));
        }
    }

    @Test
    @DisplayName("os quatro perfis entram pela tela e enxergam apenas o menu permitido")
    void quatroPerfisPelaTela() {
        String[][] contas = {{"paulo@lojacarro.com", "Paulo"}, {"lucas@lojacarro.com", "Lucas"},
                {"brunno@lojacarro.com", "Brunno"}, {"emanuel@lojacarro.com", "Emanuel"}};
        for (String[] c : contas) {
            entrarPelaTela(c[0], SENHA);
            assertEquals(c[1], esperarVisivel("usuario-nome").getText());
            boolean admin = c[1].equals("Paulo"), funcionario = !c[1].equals("Emanuel");
            assertEquals(admin, existe("nav-logs"), "menu Logs de auditoria so para ADMIN: " + c[1]);
            assertEquals(admin, existe("nav-financeiro"), "menu Financeiro so para ADMIN: " + c[1]);
            assertEquals(funcionario, existe("nav-usuarios"), "menu Usuarios so para funcionarios: " + c[1]);
            sair();
        }
    }

    @Test
    @DisplayName("admin edita um veiculo pela tela e o evento aparece na tela de logs (RabbitMQ -> logs-api -> MySQL)")
    void adminEditaVeiculoEVeNosLogs() {
        entrarPelaTela("paulo@lojacarro.com", SENHA);
        abrirPagina("carros");
        clicar(cartaoDoVeiculo("Corolla").findElement(id("car-editar")));
        preencher("car-preco", "108900");
        clicar("car-salvar");
        esperarToastContendo("Veículo salvo com sucesso");

        abrirPagina("logs");
        esperarVisivel("tabela-logs");
        WebDriverWait aguarda = new WebDriverWait(driver, Duration.ofSeconds(30));
        aguarda.until(d -> {
            d.findElement(id("logs-atualizar")).click();
            return d.findElements(id("log-linha")).stream()
                    .anyMatch(l -> l.getText().contains("CARRO_ATUALIZADO") && l.getText().contains("paulo@lojacarro.com")
                            && l.getText().contains("Corolla"));
        });
        assertFalse(existe("logs-erro"), "a tela de logs nao deve mostrar erro");
        assertTrue(todos("log-linha").size() >= 1);
    }
}
