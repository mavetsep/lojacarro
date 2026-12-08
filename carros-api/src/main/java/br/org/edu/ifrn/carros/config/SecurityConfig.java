package br.org.edu.ifrn.carros.config;
import br.org.edu.ifrn.carros.security.JwtService;
import com.nimbusds.jose.jwk.source.ImmutableSecret;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.web.SecurityFilterChain;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
            .cors(Customizer.withDefaults())          // usa o bean corsConfigurationSource (abaixo)
            .csrf(AbstractHttpConfigurer::disable)   // API stateless com Bearer token, sem cookies
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/error").permitAll()
                // Documentacao da API (Swagger/OpenAPI): so descreve os endpoints, nao expoe dados.
                .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                // Arquivos do frontend compilado (pasta ./frontend, se existir): so leitura de arquivos estaticos.
                .requestMatchers(HttpMethod.GET, "/", "/index.html", "/config.js", "/assets/**", "/favicon.ico").permitAll()
                .requestMatchers(HttpMethod.POST, "/auth/register", "/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/auth/me").authenticated()
                // Visitantes podem consultar carros. Funcionarios podem gerenciar.
                .requestMatchers(HttpMethod.GET, "/carros", "/carros/*", "/carros/*/foto").permitAll()
                .requestMatchers("/carros/**").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR")
                // Clientes cuidam dos seus agendamentos. Funcionarios cuidam de todos.
                .requestMatchers(HttpMethod.POST, "/test-drives").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR", "CLIENT")
                .requestMatchers(HttpMethod.GET, "/test-drives/meus").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR", "CLIENT")
                .requestMatchers(HttpMethod.GET, "/test-drives/*").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR", "CLIENT")
                .requestMatchers(HttpMethod.PATCH, "/test-drives/*/cancelar").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR", "CLIENT")
                .requestMatchers("/test-drives", "/test-drives/**").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR")
                .requestMatchers("/usuarios/**", "/vendas/**").hasAnyRole("ADMIN", "GERENTE", "VENDEDOR")
                // Financeiro e administracao ficam restritos ao administrador.
                .requestMatchers("/contabilidade/**", "/adm/**").hasRole("ADMIN")
                // Padrao seguro: qualquer rota nao prevista exige ADMIN.
                .anyRequest().hasRole("ADMIN"))
            .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(conversor())));
        return http.build();
    }

    /**
     * CORS: so as origens listadas em CORS_ALLOWED_ORIGINS (separadas por virgula) podem chamar a API
     * a partir de um navegador. Nao e autenticacao: o JWT continua sendo exigido nas rotas protegidas.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource(
            @Value("${app.cors.allowed-origins}") List<String> origens) {
        CorsConfiguration c = new CorsConfiguration();
        c.setAllowedOrigins(origens.stream().map(String::trim).filter(o -> !o.isEmpty()).toList());
        c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        c.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        c.setMaxAge(Duration.ofHours(1));
        UrlBasedCorsConfigurationSource fonte = new UrlBasedCorsConfigurationSource();
        fonte.registerCorsConfiguration("/**", c);
        return fonte;
    }

    private JwtAuthenticationConverter conversor() {
        JwtAuthenticationConverter c = new JwtAuthenticationConverter();
        c.setJwtGrantedAuthoritiesConverter(jwt -> {
            String perfil = jwt.getClaimAsString("perfil");
            return perfil == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + perfil));
        });
        return c;
    }

    @Bean
    public PasswordEncoder passwordEncoder() { return new BCryptPasswordEncoder(); }

    @Bean
    public SecretKey jwtSecretKey(@Value("${app.jwt.secret:}") String segredo) {
        if (segredo == null || segredo.isBlank()) {
            throw new IllegalStateException("JWT_SECRET nao definido. Defina a variavel de ambiente JWT_SECRET "
                    + "(minimo 32 caracteres, o mesmo valor no carros-api e no logs-api) ou app.jwt.secret em local.properties.");
        }
        byte[] bytes = segredo.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException("JWT_SECRET deve ter pelo menos 32 caracteres.");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey jwtSecretKey) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(jwtSecretKey));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey jwtSecretKey) {
        NimbusJwtDecoder decoder = NimbusJwtDecoder.withSecretKey(jwtSecretKey)
                .macAlgorithm(MacAlgorithm.HS256).build();
        OAuth2TokenValidator<Jwt> validador = new DelegatingOAuth2TokenValidator<>(
                new JwtTimestampValidator(Duration.ZERO),
                new JwtIssuerValidator(JwtService.EMISSOR));
        decoder.setJwtValidator(validador);
        return decoder;
    }
}
