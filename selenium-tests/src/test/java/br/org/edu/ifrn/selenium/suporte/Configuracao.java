package br.org.edu.ifrn.selenium.suporte;

/** Configuracao dos testes. Tudo pode ser trocado com -Dpropriedade=valor ou variavel de ambiente. */
public final class Configuracao {
    private Configuracao() {}

    public static final String FRONTEND_URL = valor("frontend.url", "FRONTEND_URL", "http://localhost:5174");
    public static final String API_URL = valor("api.url", "API_URL", "http://localhost:8085");
    public static final String ADMIN_EMAIL = valor("admin.email", "SELENIUM_ADMIN_EMAIL", "admin-selenium@teste.local");
    public static final String ADMIN_SENHA = valor("admin.senha", "SELENIUM_ADMIN_SENHA", "SenhaAdmin123");
    public static final boolean HEADLESS = Boolean.parseBoolean(valor("headless", "HEADLESS", "true"));
    /** chrome, edge ou firefox. Vazio = usa o Chrome se estiver instalado, senao o Edge. */
    public static final String NAVEGADOR = valor("navegador", "NAVEGADOR", "");
    public static final String SENHA_PADRAO = "Senha12345";

    private static String valor(String propriedade, String ambiente, String padrao) {
        String p = System.getProperty(propriedade);
        if (p != null && !p.isBlank()) return p;
        String e = System.getenv(ambiente);
        return e != null && !e.isBlank() ? e : padrao;
    }
}
