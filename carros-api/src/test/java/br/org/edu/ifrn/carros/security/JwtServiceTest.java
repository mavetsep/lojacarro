package br.org.edu.ifrn.carros.security;

import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Teste unitario do JwtService: gera e valida tokens reais, sem Spring e sem banco. */
class JwtServiceTest {
    private static final SecretKey CHAVE = new SecretKeySpec(
            "chave-de-teste-com-mais-de-32-caracteres!".getBytes(), "HmacSHA256");
    private final JwtService service = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(CHAVE)), 60);

    private NimbusJwtDecoder decoder(SecretKey chave) {
        NimbusJwtDecoder d = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        d.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO), new JwtIssuerValidator(JwtService.EMISSOR)));
        return d;
    }

    private Usuario ana() {
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(42L);
        when(u.getEmail()).thenReturn("ana@teste.local");
        when(u.getPerfil()).thenReturn(Perfil.VENDEDOR);
        return u;
    }

    @Test
    @DisplayName("o token carrega id, e-mail e perfil, e nao contem senha")
    void tokenTemOsDadosCertos() {
        String token = service.gerar(ana()).token();

        Jwt jwt = decoder(CHAVE).decode(token);
        assertThat(jwt.getSubject()).isEqualTo("42");
        assertThat(jwt.getClaimAsString("email")).isEqualTo("ana@teste.local");
        assertThat(jwt.getClaimAsString("perfil")).isEqualTo("VENDEDOR");
        assertThat(jwt.getClaims()).doesNotContainKeys("senha", "password");
    }

    @Test
    @DisplayName("token expirado ou assinado com outra chave e rejeitado")
    void tokenInvalidoERejeitado() {
        Instant agora = Instant.now();
        String expirado = service.gerar(ana(), agora.minusSeconds(7200), agora.minusSeconds(3600));
        SecretKey outra = new SecretKeySpec("outra-chave-totalmente-diferente-123456".getBytes(), "HmacSHA256");
        String deOutra = new JwtService(new NimbusJwtEncoder(new ImmutableSecret<>(outra)), 60).gerar(ana()).token();

        assertThatThrownBy(() -> decoder(CHAVE).decode(expirado)).isInstanceOf(JwtException.class);
        assertThatThrownBy(() -> decoder(CHAVE).decode(deOutra)).isInstanceOf(JwtException.class);
    }
}
