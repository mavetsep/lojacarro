package br.org.edu.ifrn.carros.support;

import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.repository.VendaRepository;
import br.org.edu.ifrn.carros.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Base dos testes de integracao: sobe a aplicacao inteira com banco H2 em memoria,
 * sem RabbitMQ (o RabbitTemplate e simulado) e com uma pasta de uploads temporaria.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(RelogioDeTesteConfig.class)
public abstract class BaseIntegrationTest {
    public static final String SENHA = "senha12345";
    private static final Path UPLOADS = criarPastaDeUploads();
    private static final AtomicInteger SEQUENCIA = new AtomicInteger();

    @Autowired protected MockMvc mvc;
    @Autowired protected ObjectMapper json;
    @Autowired protected UsuarioRepository usuarios;
    @Autowired protected CarroRepository carros;
    @Autowired protected TestDriveRepository testDrives;
    @Autowired protected VendaRepository vendas;
    @Autowired protected PasswordEncoder encoder;
    @Autowired protected JwtService jwtService;
    @Autowired protected JwtEncoder jwtEncoder;
    @MockitoBean protected RabbitTemplate rabbit;

    @DynamicPropertySource
    static void propriedades(DynamicPropertyRegistry registry) {
        registry.add("app.uploads.dir", () -> UPLOADS.toString());
    }

    private static Path criarPastaDeUploads() {
        try {
            Path pasta = Files.createTempDirectory("lojacarro-uploads-teste");
            pasta.toFile().deleteOnExit();
            return pasta;
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    protected static Path pastaDeUploads() { return UPLOADS; }

    @BeforeEach
    void limparBanco() {
        testDrives.deleteAll();
        vendas.deleteAll();
        carros.deleteAll();
        usuarios.deleteAll();
    }

    protected Usuario criarUsuario(Perfil perfil) {
        int n = SEQUENCIA.incrementAndGet();
        String email = perfil.name().toLowerCase() + n + "@teste.local";
        return usuarios.save(new Usuario(perfil.name() + " " + n, email, encoder.encode(SENHA), perfil));
    }

    protected String tokenDe(Usuario usuario) {
        return jwtService.gerar(usuario).token();
    }

    protected String bearer(Usuario usuario) { return "Bearer " + tokenDe(usuario); }

    protected Carro criarCarro() { return criarCarro("Fiat", "Argo", 2022, 55000); }

    protected Carro criarCarro(String marca, String modelo, int ano, int preco) {
        return carros.save(new Carro(marca, modelo, ano, ano, "Branco", 20000, Combustivel.FLEX,
                Cambio.MANUAL, BigDecimal.valueOf(preco), "Carro de teste", null));
    }

    /** Token assinado com a chave correta, mas que ja expirou. */
    protected String tokenExpirado(Usuario usuario) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(JwtService.EMISSOR)
                .subject(String.valueOf(usuario.getId()))
                .issuedAt(agora.minusSeconds(7200)).expiresAt(agora.minusSeconds(3600))
                .claim("email", usuario.getEmail()).claim("perfil", usuario.getPerfil().name()).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
