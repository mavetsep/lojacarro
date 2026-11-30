package br.org.edu.ifrn.selenium.suporte;

import org.openqa.selenium.json.Json;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Cliente HTTP simples da API, usado so para montar os dados de cada teste (o que e testado e a tela). */
public class ApiLoja {
    public record Resposta(int status, String corpo) {
        @SuppressWarnings("unchecked")
        public Map<String, Object> objeto() { return new Json().toType(corpo, Map.class); }

        @SuppressWarnings("unchecked")
        public List<Map<String, Object>> lista() { return new Json().toType(corpo, List.class); }
    }

    private final HttpClient http = HttpClient.newHttpClient();
    private final String base = Configuracao.API_URL;

    public Resposta enviar(String metodo, String caminho, String token, String corpoJson) {
        HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(base + caminho));
        if (token != null) req.header("Authorization", "Bearer " + token);
        if (corpoJson != null) req.header("Content-Type", "application/json");
        req.method(metodo, corpoJson == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(corpoJson));
        return executar(req.build());
    }

    private Resposta executar(HttpRequest req) {
        try {
            HttpResponse<String> r = http.send(req, HttpResponse.BodyHandlers.ofString());
            return new Resposta(r.statusCode(), r.body());
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException("Falha ao chamar a API em " + req.uri(), e);
        }
    }

    public String login(String email, String senha) {
        Resposta r = enviar("POST", "/auth/login", null, "{\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}");
        if (r.status() != 200) throw new IllegalStateException("Login falhou (" + r.status() + "): " + r.corpo());
        return (String) r.objeto().get("token");
    }

    public String tokenAdmin() { return login(Configuracao.ADMIN_EMAIL, Configuracao.ADMIN_SENHA); }

    public long registrarCliente(String nome, String email, String senha) {
        Resposta r = enviar("POST", "/auth/register", null,
                "{\"nome\":\"" + nome + "\",\"email\":\"" + email + "\",\"senha\":\"" + senha + "\"}");
        if (r.status() != 201) throw new IllegalStateException("Cadastro falhou (" + r.status() + "): " + r.corpo());
        return ((Number) r.objeto().get("id")).longValue();
    }

    /** Cria um usuario de qualquer perfil (precisa do token de um administrador). */
    public long criarUsuario(String tokenAdmin, String nome, String email, String senha, String perfil) {
        Resposta r = enviar("POST", "/usuarios", tokenAdmin, "{\"nome\":\"" + nome + "\",\"email\":\"" + email
                + "\",\"senha\":\"" + senha + "\",\"perfil\":\"" + perfil + "\"}");
        if (r.status() != 201) throw new IllegalStateException("Criar usuario falhou (" + r.status() + "): " + r.corpo());
        return ((Number) r.objeto().get("id")).longValue();
    }

    public long criarCarro(String tokenAdmin, String marca, String modelo, int ano, int preco) {
        String corpo = "{\"marca\":\"" + marca + "\",\"modelo\":\"" + modelo + "\",\"anoFabricacao\":" + ano
                + ",\"anoModelo\":" + ano + ",\"cor\":\"Prata\",\"quilometragem\":12000,\"combustivel\":\"FLEX\","
                + "\"cambio\":\"MANUAL\",\"preco\":" + preco + ",\"descricao\":\"Carro criado para teste automatizado\"}";
        Resposta r = enviar("POST", "/carros", tokenAdmin, corpo);
        if (r.status() != 201) throw new IllegalStateException("Criar carro falhou (" + r.status() + "): " + r.corpo());
        return ((Number) r.objeto().get("id")).longValue();
    }

    public Resposta alterarStatusCarro(String tokenAdmin, long carroId, String status) {
        return enviar("PATCH", "/carros/" + carroId + "/status", tokenAdmin, "{\"status\":\"" + status + "\"}");
    }

    public Resposta agendar(String token, long carroId, String dataHora, Long clienteId) {
        String corpo = "{\"carroId\":" + carroId + ",\"dataHora\":\"" + dataHora + "\""
                + (clienteId == null ? "" : ",\"clienteId\":" + clienteId) + "}";
        return enviar("POST", "/test-drives", token, corpo);
    }

    public long agendarOk(String token, long carroId, String dataHora) {
        Resposta r = agendar(token, carroId, dataHora, null);
        if (r.status() != 201) throw new IllegalStateException("Agendar falhou (" + r.status() + "): " + r.corpo());
        return ((Number) r.objeto().get("id")).longValue();
    }

    public List<Map<String, Object>> meusTestDrives(String token) {
        return enviar("GET", "/test-drives/meus", token, null).lista();
    }

    public Resposta enviarFoto(String tokenAdmin, long carroId, Path arquivo, String tipo) {
        try {
            String limite = "----lojacarro" + UUID.randomUUID();
            ByteArrayOutputStream corpo = new ByteArrayOutputStream();
            corpo.write(("--" + limite + "\r\nContent-Disposition: form-data; name=\"arquivo\"; filename=\""
                    + arquivo.getFileName() + "\"\r\nContent-Type: " + tipo + "\r\n\r\n").getBytes(StandardCharsets.UTF_8));
            corpo.write(Files.readAllBytes(arquivo));
            corpo.write(("\r\n--" + limite + "--\r\n").getBytes(StandardCharsets.UTF_8));
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/carros/" + carroId + "/foto"))
                    .header("Authorization", "Bearer " + tokenAdmin)
                    .header("Content-Type", "multipart/form-data; boundary=" + limite)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(corpo.toByteArray())).build();
            return executar(req);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public byte[] baixarFoto(long carroId) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/carros/" + carroId + "/foto")).GET().build();
            return http.send(req, HttpResponse.BodyHandlers.ofByteArray()).body();
        } catch (IOException | InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }
}
