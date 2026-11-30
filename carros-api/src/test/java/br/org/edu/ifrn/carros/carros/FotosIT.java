package br.org.edu.ifrn.carros.carros;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.support.BaseIntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FotosIT extends BaseIntegrationTest {
    private String admin;
    private String cliente;

    @BeforeEach
    void tokens() {
        admin = bearer(criarUsuario(Perfil.ADMIN));
        cliente = bearer(criarUsuario(Perfil.CLIENT));
    }

    private static byte[] imagem(String formato) throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(20, 10, BufferedImage.TYPE_INT_RGB), formato, saida);
        return saida.toByteArray();
    }

    private ResultActions enviar(Long carroId, String token, MockMultipartFile arquivo) throws Exception {
        var req = multipart("/carros/" + carroId + "/foto").file(arquivo);
        if (token != null) req.header("Authorization", token);
        return mvc.perform(req);
    }

    private static MockMultipartFile arquivo(String nome, String tipo, byte[] bytes) {
        return new MockMultipartFile("arquivo", nome, tipo, bytes);
    }

    private Path arquivoNoDisco(Long carroId) {
        String nome = carros.findById(carroId).orElseThrow().getFotoPrincipal();
        return pastaDeUploads().resolve(nome);
    }

    @Test
    @DisplayName("upload de PNG valido grava o arquivo e atualiza a referencia no banco")
    void uploadValido() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), admin, arquivo("foto.png", "image/png", imagem("png")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fotoUrl").value("/carros/" + c.getId() + "/foto"));
        String nome = carros.findById(c.getId()).orElseThrow().getFotoPrincipal();
        assertThat(nome).endsWith(".png");
        assertThat(Files.exists(pastaDeUploads().resolve(nome))).isTrue();
    }

    @Test
    @DisplayName("upload de JPG valido e aceito")
    void uploadJpg() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), admin, arquivo("foto.jpg", "image/jpeg", imagem("jpg"))).andExpect(status().isOk());
        assertThat(carros.findById(c.getId()).orElseThrow().getFotoPrincipal()).endsWith(".jpg");
    }

    @Test
    @DisplayName("consulta da foto e publica e devolve a imagem enviada")
    void consultaDaFoto() throws Exception {
        Carro c = criarCarro();
        byte[] bytes = imagem("png");
        enviar(c.getId(), admin, arquivo("foto.png", "image/png", bytes)).andExpect(status().isOk());
        mvc.perform(get("/carros/" + c.getId() + "/foto"))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(bytes));
    }

    @Test
    @DisplayName("consulta da foto de veiculo sem foto retorna 404")
    void consultaSemFoto() throws Exception {
        Carro c = criarCarro();
        mvc.perform(get("/carros/" + c.getId() + "/foto")).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("substituir a foto remove o arquivo anterior e aponta para o novo")
    void substituicao() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), admin, arquivo("a.png", "image/png", imagem("png"))).andExpect(status().isOk());
        Path antiga = arquivoNoDisco(c.getId());
        enviar(c.getId(), admin, arquivo("b.jpg", "image/jpeg", imagem("jpg"))).andExpect(status().isOk());
        Path nova = arquivoNoDisco(c.getId());
        assertThat(nova).isNotEqualTo(antiga);
        assertThat(Files.exists(antiga)).isFalse();
        assertThat(Files.exists(nova)).isTrue();
    }

    @Test
    @DisplayName("formato invalido e rejeitado com 415, mesmo com extensao e tipo de imagem falsos")
    void formatoInvalido() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), admin, arquivo("texto.txt", "text/plain", "ola".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isUnsupportedMediaType());
        enviar(c.getId(), admin, arquivo("falso.png", "image/png", "isto nao e uma imagem de verdade".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isUnsupportedMediaType());
        enviar(c.getId(), admin, arquivo("script.jpg", "image/jpeg", "<script>alert(1)</script>".getBytes(StandardCharsets.UTF_8)))
                .andExpect(status().isUnsupportedMediaType());
        assertThat(carros.findById(c.getId()).orElseThrow().getFotoPrincipal()).isNull();
    }

    @Test
    @DisplayName("arquivo acima de 5 MB e rejeitado com 413")
    void arquivoGrande() throws Exception {
        Carro c = criarCarro();
        byte[] grande = new byte[5 * 1024 * 1024 + 1];
        byte[] png = imagem("png");
        System.arraycopy(png, 0, grande, 0, png.length);
        enviar(c.getId(), admin, arquivo("grande.png", "image/png", grande)).andExpect(status().isPayloadTooLarge());
        assertThat(carros.findById(c.getId()).orElseThrow().getFotoPrincipal()).isNull();
    }

    @Test
    @DisplayName("arquivo vazio e rejeitado com 400")
    void arquivoVazio() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), admin, arquivo("vazio.png", "image/png", new byte[0])).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("upload para veiculo inexistente retorna 404")
    void veiculoInexistente() throws Exception {
        enviar(999999L, admin, arquivo("foto.png", "image/png", imagem("png"))).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("upload sem autorizacao: visitante recebe 401 e cliente recebe 403")
    void semAutorizacao() throws Exception {
        Carro c = criarCarro();
        enviar(c.getId(), null, arquivo("foto.png", "image/png", imagem("png"))).andExpect(status().isUnauthorized());
        enviar(c.getId(), cliente, arquivo("foto.png", "image/png", imagem("png"))).andExpect(status().isForbidden());
        assertThat(carros.findById(c.getId()).orElseThrow().getFotoPrincipal()).isNull();
    }
}
