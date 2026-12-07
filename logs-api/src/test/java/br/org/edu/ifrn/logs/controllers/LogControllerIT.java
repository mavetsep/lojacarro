package br.org.edu.ifrn.logs.controllers;

import br.org.edu.ifrn.logs.model.LogOperacao;
import br.org.edu.ifrn.logs.repository.LogOperacaoRepository;
import br.org.edu.ifrn.logs.events.ModuloEvento;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.spec.SecretKeySpec;
import java.time.Instant;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Integracao do logs-api: seguranca (401/403), consulta de logs pelo ADMIN e CORS. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LogControllerIT {
    @Autowired MockMvc mvc;
    @Autowired LogOperacaoRepository repository;
    @MockitoBean RabbitTemplate rabbit;
    @Value("${app.jwt.secret}") String segredo;

    @BeforeEach
    void limpar() {
        repository.deleteAll();
    }

    private String token(String perfil, String emissor, long validadeSegundos) {
        Instant agora = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder().issuer(emissor).subject("1")
                .issuedAt(agora.minusSeconds(7200)).expiresAt(agora.plusSeconds(validadeSegundos))
                .claim("email", "alguem@teste.local").claim("perfil", perfil).build();
        NimbusJwtEncoder encoder = new NimbusJwtEncoder(new ImmutableSecret<>(
                new SecretKeySpec(segredo.getBytes(), "HmacSHA256")));
        return "Bearer " + encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    @Test
    @DisplayName("sem token a consulta de logs responde 401")
    void semToken() throws Exception {
        mvc.perform(get("/logs")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("token invalido, expirado ou de outro emissor e rejeitado (401)")
    void tokensInvalidos() throws Exception {
        mvc.perform(get("/logs").header("Authorization", "Bearer isto.nao.e.jwt")).andExpect(status().isUnauthorized());
        mvc.perform(get("/logs").header("Authorization", token("ADMIN", "carros-api", -60)))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/logs").header("Authorization", token("ADMIN", "outro-sistema", 600)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("cliente, vendedor e gerente nao consultam os logs (403)")
    void somenteAdmin() throws Exception {
        for (String perfil : new String[]{"CLIENT", "VENDEDOR", "GERENTE"}) {
            mvc.perform(get("/logs").header("Authorization", token(perfil, "carros-api", 600)))
                    .andExpect(status().isForbidden());
        }
    }

    @Test
    @DisplayName("administrador consulta os logs: horario, usuario, acao e detalhes")
    void adminConsulta() throws Exception {
        repository.saveAndFlush(new LogOperacao(new ModuloEvento("ev-1", "USUARIOS", "LOGIN", 3L,
                "Login de Ana", "2030-01-07T13:00:00Z", "ana@teste.local")));

        mvc.perform(get("/logs").header("Authorization", token("ADMIN", "carros-api", 600)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].acao").value("LOGIN"))
                .andExpect(jsonPath("$.content[0].usuario").value("ana@teste.local"))
                .andExpect(jsonPath("$.content[0].descricao").value("Login de Ana"))
                .andExpect(jsonPath("$.content[0].ocorridoEm").exists());
    }

    @Test
    @DisplayName("CORS: origem permitida recebe o cabecalho; origem desconhecida e recusada")
    void cors() throws Exception {
        mvc.perform(options("/logs").header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET")
                        .header("Access-Control-Request-Headers", "authorization"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
        mvc.perform(options("/logs").header("Origin", "http://site-malicioso.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Access-Control-Allow-Origin", nullValue()));
    }
}
