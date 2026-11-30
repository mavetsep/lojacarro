package br.org.edu.ifrn.selenium.suporte;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestInfo;
import org.junit.jupiter.api.extension.AfterTestExecutionCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.OutputType;
import org.openqa.selenium.TakesScreenshot;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.Select;
import org.openqa.selenium.support.ui.WebDriverWait;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

/**
 * Base de todos os testes de tela: abre um navegador novo por teste, tira print quando o teste falha
 * e fecha o navegador no final. Nao usa Thread.sleep: so esperas explicitas (WebDriverWait).
 */
public abstract class BaseSeleniumTest {
    protected static final Duration ESPERA = Duration.ofSeconds(10);
    protected static final Path PRINTS = Path.of("target", "screenshots");
    protected static final String TOKEN_KEY = "lojacarro_token";

    protected WebDriver driver;
    protected WebDriverWait espera;
    protected final ApiLoja api = new ApiLoja();
    protected String nomeDoTeste = "teste";

    @RegisterExtension
    final AfterTestExecutionCallback printQuandoFalha = new AfterTestExecutionCallback() {
        @Override
        public void afterTestExecution(ExtensionContext context) {
            if (context.getExecutionException().isPresent() && driver != null) tirarPrint(nomeDoTeste);
        }
    };

    @BeforeEach
    void abrirNavegador(TestInfo info) {
        nomeDoTeste = info.getTestClass().map(Class::getSimpleName).orElse("") + "_"
                + info.getTestMethod().map(m -> m.getName()).orElse("teste");
        driver = Navegador.criar();
        driver.manage().timeouts().implicitlyWait(Duration.ZERO);
        espera = new WebDriverWait(driver, ESPERA);
    }

    @AfterEach
    void fecharNavegador() {
        if (driver != null) driver.quit();
    }

    private void tirarPrint(String nome) {
        try {
            Files.createDirectories(PRINTS);
            byte[] png = ((TakesScreenshot) driver).getScreenshotAs(OutputType.BYTES);
            Files.write(PRINTS.resolve(nome + ".png"), png);
        } catch (IOException | RuntimeException e) {
            System.err.println("Nao foi possivel salvar o print de " + nome + ": " + e.getMessage());
        }
    }

    // ---------------- dados unicos ----------------

    protected static String unico() { return UUID.randomUUID().toString().substring(0, 8); }

    protected String novoEmail() { return "cliente-" + unico() + "@teste.local"; }

    /** Proximo dia de atendimento (segunda a sabado) depois de N dias, no formato yyyy-MM-dd. */
    protected static LocalDate diaUtil(int diasAFrente) {
        LocalDate d = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(diasAFrente);
        while (d.getDayOfWeek() == DayOfWeek.SUNDAY) d = d.plusDays(1);
        return d;
    }

    protected static String horario(LocalDate dia, String hora) { return dia + "T" + hora + ":00"; }

    // ---------------- navegacao ----------------

    protected void abrir(String hash) { driver.get(Configuracao.FRONTEND_URL + (hash == null ? "" : "/#/" + hash)); }

    /** Entra pela tela de login, como um usuario de verdade. */
    protected void entrarPelaTela(String email, String senha) {
        abrir("inicio");
        clicar("btn-entrar");
        preencher("auth-email", email);
        preencher("auth-senha", senha);
        clicar("auth-enviar");
        esperarVisivel("usuario-nome");
    }

    /** Atalho para os testes que nao sao de login: grava o token da API no navegador e recarrega. */
    protected void entrarComToken(String email, String senha, String hash) {
        String token = api.login(email, senha);
        abrir("inicio");
        esperarVisivel("btn-entrar");
        ((JavascriptExecutor) driver).executeScript("sessionStorage.setItem(arguments[0], arguments[1])", TOKEN_KEY, token);
        driver.navigate().refresh();
        esperarVisivel("usuario-nome");
        abrir(hash);
    }

    protected void sair() {
        clicar("btn-sair");
        esperarVisivel("btn-entrar");
    }

    // ---------------- elementos ----------------

    protected static By id(String testId) { return By.cssSelector("[data-testid='" + testId + "']"); }

    protected WebElement esperarVisivel(String testId) {
        return espera.until(ExpectedConditions.visibilityOfElementLocated(id(testId)));
    }

    protected WebElement esperarVisivel(By by) { return espera.until(ExpectedConditions.visibilityOfElementLocated(by)); }

    protected void esperarSumir(String testId) {
        espera.until(ExpectedConditions.invisibilityOfElementLocated(id(testId)));
    }

    protected void clicar(String testId) {
        espera.until(ExpectedConditions.elementToBeClickable(id(testId))).click();
    }

    protected void clicar(WebElement elemento) {
        espera.until(ExpectedConditions.elementToBeClickable(elemento)).click();
    }

    protected void preencher(String testId, String texto) {
        WebElement campo = esperarVisivel(testId);
        campo.clear();
        campo.sendKeys(texto);
    }

    protected void escolher(String testId, String valor) {
        new Select(esperarVisivel(testId)).selectByValue(valor);
    }

    /** O campo datetime-local do navegador e chato de digitar; isto define o valor como o React espera. */
    protected void preencherDataHora(String testId, String dataHora) {
        WebElement campo = esperarVisivel(testId);
        ((JavascriptExecutor) driver).executeScript(
                "const el = arguments[0];"
                        + "Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value').set.call(el, arguments[1]);"
                        + "el.dispatchEvent(new Event('input', { bubbles: true }));", campo, dataHora);
    }

    protected boolean campoValido(String testId) {
        return Boolean.TRUE.equals(((JavascriptExecutor) driver).executeScript("return arguments[0].checkValidity()", esperarVisivel(testId)));
    }

    protected List<WebElement> todos(String testId) { return driver.findElements(id(testId)); }

    protected boolean existe(String testId) { return !todos(testId).isEmpty(); }

    protected String textoDoToast() { return esperarVisivel("toast").getText(); }

    protected void esperarToastContendo(String trecho) {
        espera.until(d -> d.findElements(id("toast")).stream().anyMatch(t -> t.getText().contains(trecho)));
    }

    protected String textoDaPagina() { return driver.findElement(By.tagName("body")).getText(); }

    protected String hashAtual() { return (String) ((JavascriptExecutor) driver).executeScript("return window.location.hash"); }

    protected String tokenGuardado() {
        return (String) ((JavascriptExecutor) driver).executeScript("return sessionStorage.getItem(arguments[0])", TOKEN_KEY);
    }

    // ---------------- listagem de veiculos ----------------

    /** Abre a pagina de veiculos e filtra pelo modelo (que e unico em cada teste). */
    protected void buscarVeiculo(String texto) {
        abrirPagina("carros");
        preencher("busca-veiculos", texto);
    }

    protected void abrirPagina(String pagina) {
        clicar("nav-" + pagina);
        espera.until(d -> d.getCurrentUrl().endsWith("#/" + pagina));
    }

    protected WebElement cartaoDoVeiculo(String modelo) {
        return espera.until(d -> d.findElements(id("car-card")).stream()
                .filter(c -> c.getText().contains(modelo)).findFirst().orElse(null));
    }

    protected void esperarSemCartao(String modelo) {
        espera.until(d -> d.findElements(id("car-card")).stream().noneMatch(c -> c.getText().contains(modelo)));
    }
}
