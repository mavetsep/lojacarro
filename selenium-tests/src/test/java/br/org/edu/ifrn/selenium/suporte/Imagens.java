package br.org.edu.ifrn.selenium.suporte;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Gera arquivos de imagem (e um arquivo que nao e imagem) em pasta temporaria, para os testes de upload. */
public final class Imagens {
    private Imagens() {}

    public static Path png(int largura, int altura, Color cor) {
        try {
            BufferedImage imagem = new BufferedImage(largura, altura, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = imagem.createGraphics();
            g.setColor(cor);
            g.fillRect(0, 0, largura, altura);
            g.dispose();
            Path arquivo = Files.createTempFile("foto-teste-", ".png");
            ImageIO.write(imagem, "png", arquivo.toFile());
            arquivo.toFile().deleteOnExit();
            return arquivo;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Path textoComoImagem() {
        try {
            Path arquivo = Files.createTempFile("falso-", ".png");
            Files.write(arquivo, "isto nao e uma imagem".getBytes(StandardCharsets.UTF_8));
            arquivo.toFile().deleteOnExit();
            return arquivo;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    public static Path arquivoTxt() {
        try {
            Path arquivo = Files.createTempFile("documento-", ".txt");
            Files.write(arquivo, "texto".getBytes(StandardCharsets.UTF_8));
            arquivo.toFile().deleteOnExit();
            return arquivo;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }
}
