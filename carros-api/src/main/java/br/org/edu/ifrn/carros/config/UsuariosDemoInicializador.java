package br.org.edu.ifrn.carros.config;

import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Usuarios de demonstracao (somente com DEMO_USERS_ENABLED=true). A senha vem de DEMO_USERS_PASSWORD
 * (nao existe senha no codigo) e e gravada com BCrypt. Cada conta so e criada se o e-mail ainda nao existir:
 * contas existentes nunca sao alteradas, e as senhas nao sao redefinidas a cada reinicializacao.
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "app.demo.users.enabled", havingValue = "true")
public class UsuariosDemoInicializador implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(UsuariosDemoInicializador.class);

    private record Conta(String nome, String email, Perfil perfil) {}

    private static final List<Conta> CONTAS = List.of(
            new Conta("Paulo", "paulo@lojacarro.com", Perfil.ADMIN),
            new Conta("Lucas", "lucas@lojacarro.com", Perfil.GERENTE),
            new Conta("Brunno", "brunno@lojacarro.com", Perfil.VENDEDOR),
            new Conta("Emanuel", "emanuel@lojacarro.com", Perfil.CLIENT));

    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    private final String senha;

    public UsuariosDemoInicializador(UsuarioRepository repository, PasswordEncoder encoder,
                                     @Value("${app.demo.users.password:}") String senha) {
        this.repository = repository;
        this.encoder = encoder;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (senha.length() < 8) {
            log.error("DEMO_USERS_ENABLED=true, mas DEMO_USERS_PASSWORD esta vazia ou tem menos de 8 caracteres: "
                    + "usuarios de demonstracao NAO foram criados.");
            return;
        }
        int criados = 0;
        for (Conta c : CONTAS) {
            if (repository.existsByEmailIgnoreCase(c.email())) continue;
            repository.save(new Usuario(c.nome(), c.email(), encoder.encode(senha), c.perfil()));
            criados++;
        }
        log.info("Usuarios de demonstracao: {} criado(s), {} ja existiam.", criados, CONTAS.size() - criados);
    }
}
