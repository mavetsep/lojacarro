package br.org.edu.ifrn.carros.config;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * Cria o primeiro ADMIN somente quando ADMIN_EMAIL e ADMIN_PASSWORD estao definidos.
 * Nunca altera um usuario ja existente (nao promove ninguem automaticamente).
 */
@Component
@Order(1)   // roda antes dos inicializadores de demonstracao (nenhum altera usuario ja existente)
public class AdminInicializador implements ApplicationRunner {
    private static final Logger log = LoggerFactory.getLogger(AdminInicializador.class);
    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    private final String nome, email, senha;

    public AdminInicializador(UsuarioRepository repository, PasswordEncoder encoder,
                              @Value("${app.admin.nome:Administrador}") String nome,
                              @Value("${app.admin.email:}") String email,
                              @Value("${app.admin.password:}") String senha) {
        this.repository = repository;
        this.encoder = encoder;
        this.nome = nome;
        this.email = email;
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email.isBlank() || senha.isBlank()) {
            log.info("ADMIN_EMAIL/ADMIN_PASSWORD nao definidos: nenhum administrador inicial criado.");
            return;
        }
        if (senha.length() < 8) {
            throw new IllegalStateException("ADMIN_PASSWORD deve ter pelo menos 8 caracteres.");
        }
        if (repository.existsByEmailIgnoreCase(email.trim())) {
            log.warn("Ja existe usuario com o e-mail do ADMIN inicial; nenhuma alteracao foi feita.");
            return;
        }
        repository.save(new Usuario(nome, email, encoder.encode(senha), Perfil.ADMIN));
        log.info("Administrador inicial criado: {}", email.trim());
    }
}
