package br.org.edu.ifrn.carros.services;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.PathResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Iterator;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Guarda as imagens em um diretorio local (configuravel em app.uploads.dir).
 * O tipo do arquivo e decidido pelo CONTEUDO (assinatura), nunca pelo nome ou Content-Type enviado,
 * e o nome salvo e sempre gerado pelo sistema (UUID), evitando path traversal.
 */
@Component
public class ArmazenamentoImagens {

    public static final long TAMANHO_MAXIMO = 5L * 1024 * 1024;
    private static final int LADO_MAXIMO = 10_000;
    private static final Pattern NOME_VALIDO = Pattern.compile("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.(jpg|png|webp)$");

    private final Path diretorio;

    public ArmazenamentoImagens(@Value("${app.uploads.dir:./uploads}") String diretorio) {
        this.diretorio = Path.of(diretorio).toAbsolutePath().normalize();
        try {
            Files.createDirectories(this.diretorio);
        } catch (IOException e) {
            throw new IllegalStateException("Nao foi possivel criar o diretorio de uploads: " + this.diretorio, e);
        }
    }

    /** Valida e grava a imagem; devolve o nome do arquivo gerado. */
    public String salvar(MultipartFile arquivo) {
        if (arquivo == null || arquivo.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie um arquivo de imagem.");
        }
        if (arquivo.getSize() > TAMANHO_MAXIMO) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "A imagem deve ter no maximo 5 MB.");
        }
        try {
            return salvar(arquivo.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Valida (tipo pelo conteudo, tamanho e dimensoes) e grava a imagem com nome gerado (UUID).
     * Usado pelo upload e tambem pelo carregamento das fotos de demonstracao que acompanham o JAR.
     */
    public String salvar(byte[] bytes) {
        if (bytes == null || bytes.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Envie um arquivo de imagem.");
        }
        if (bytes.length > TAMANHO_MAXIMO) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "A imagem deve ter no maximo 5 MB.");
        }
        String extensao = detectarExtensao(bytes);
        if (extensao == null || !conteudoValido(bytes, extensao)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Arquivo invalido: envie uma imagem JPG, PNG ou WebP.");
        }
        String nome = UUID.randomUUID() + "." + extensao;
        try {
            Files.write(diretorio.resolve(nome), bytes, StandardOpenOption.CREATE_NEW);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return nome;
    }

    public Resource carregar(String nome) {
        Path arquivo = resolver(nome);
        if (arquivo == null || !Files.isRegularFile(arquivo)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Imagem nao encontrada.");
        }
        return new PathResource(arquivo);
    }

    public void remover(String nome) {
        Path arquivo = resolver(nome);
        if (arquivo == null) return;
        try {
            Files.deleteIfExists(arquivo);
        } catch (IOException ignorado) {
            // limpeza de arquivo antigo: falha nao deve desfazer a operacao principal
        }
    }

    public static String tipoMime(String nome) {
        if (nome.endsWith(".png")) return "image/png";
        if (nome.endsWith(".webp")) return "image/webp";
        return "image/jpeg";
    }

    private Path resolver(String nome) {
        if (nome == null || !NOME_VALIDO.matcher(nome).matches()) return null;
        Path p = diretorio.resolve(nome).normalize();
        return p.startsWith(diretorio) ? p : null;
    }

    static String detectarExtensao(byte[] b) {
        if (b.length >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) return "jpg";
        byte[] png = {(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A};
        if (b.length >= 8) {
            boolean igual = true;
            for (int i = 0; i < 8; i++) if (b[i] != png[i]) { igual = false; break; }
            if (igual) return "png";
        }
        if (b.length >= 16 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P'
                && b[12] == 'V' && b[13] == 'P' && b[14] == '8') return "webp";
        return null;
    }

    // JPG e PNG: confere se e uma imagem legivel e limita as dimensoes (sem decodificar tudo).
    private static boolean conteudoValido(byte[] bytes, String extensao) {
        if (extensao.equals("webp")) return true;
        try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(bytes))) {
            Iterator<ImageReader> leitores = ImageIO.getImageReaders(in);
            if (!leitores.hasNext()) return false;
            ImageReader leitor = leitores.next();
            try {
                leitor.setInput(in);
                int largura = leitor.getWidth(0);
                int altura = leitor.getHeight(0);
                return largura > 0 && altura > 0 && largura <= LADO_MAXIMO && altura <= LADO_MAXIMO;
            } finally {
                leitor.dispose();
            }
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
