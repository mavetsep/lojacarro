package br.org.edu.ifrn.selenium.suporte;

import org.openqa.selenium.WebDriver;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.edge.EdgeDriver;
import org.openqa.selenium.edge.EdgeOptions;
import org.openqa.selenium.firefox.FirefoxDriver;
import org.openqa.selenium.firefox.FirefoxOptions;

import java.nio.file.Files;
import java.nio.file.Path;

/** Cria o navegador. O Selenium Manager baixa e gerencia o driver sozinho. */
public final class Navegador {
    private Navegador() {}

    public static WebDriver criar() {
        String escolhido = Configuracao.NAVEGADOR.toLowerCase();
        if (escolhido.isEmpty()) escolhido = chromeInstalado() ? "chrome" : "edge";
        return switch (escolhido) {
            case "chrome" -> new ChromeDriver(chrome());
            case "firefox" -> new FirefoxDriver(firefox());
            case "edge" -> new EdgeDriver(edge());
            default -> throw new IllegalArgumentException("Navegador desconhecido: " + escolhido + " (use chrome, edge ou firefox)");
        };
    }

    private static ChromeOptions chrome() {
        ChromeOptions o = new ChromeOptions();
        if (Configuracao.HEADLESS) o.addArguments("--headless=new");
        o.addArguments("--window-size=1440,1000", "--lang=pt-BR", "--disable-gpu", "--no-sandbox");
        return o;
    }

    private static EdgeOptions edge() {
        EdgeOptions o = new EdgeOptions();
        if (Configuracao.HEADLESS) o.addArguments("--headless=new");
        o.addArguments("--window-size=1440,1000", "--lang=pt-BR", "--disable-gpu", "--no-sandbox");
        return o;
    }

    private static FirefoxOptions firefox() {
        FirefoxOptions o = new FirefoxOptions();
        if (Configuracao.HEADLESS) o.addArguments("-headless");
        o.addArguments("--width=1440", "--height=1000");
        return o;
    }

    private static boolean chromeInstalado() {
        String[] caminhos = {
                "C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe",
                "C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe",
                System.getenv("LOCALAPPDATA") + "\\Google\\Chrome\\Application\\chrome.exe",
                "/usr/bin/google-chrome", "/usr/bin/chromium", "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome"};
        for (String c : caminhos) {
            if (c != null && Files.exists(Path.of(c))) return true;
        }
        return false;
    }
}
