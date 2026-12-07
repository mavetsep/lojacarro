package br.org.edu.ifrn.carros.services;
import br.org.edu.ifrn.carros.dto.LoginRequest;
import br.org.edu.ifrn.carros.dto.RegisterRequest;
import br.org.edu.ifrn.carros.dto.TokenResponse;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.security.JwtService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.UUID;

@Service
public class AuthService {
    private final UsuarioRepository repository;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final ApplicationEventPublisher publisher;
    // Hash descartavel para gastar o mesmo tempo quando o e-mail nao existe.
    private final String hashFalso;

    public AuthService(UsuarioRepository repository, PasswordEncoder encoder, JwtService jwt,
                       ApplicationEventPublisher publisher) {
        this.repository = repository;
        this.encoder = encoder;
        this.jwt = jwt;
        this.publisher = publisher;
        this.hashFalso = encoder.encode(UUID.randomUUID().toString());
    }

    /** Cadastro publico: o perfil e sempre CLIENT. */
    @Transactional
    public Usuario registrar(RegisterRequest request) {
        if (repository.existsByEmailIgnoreCase(request.email().trim())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        }
        Usuario usuario;
        try {
            usuario = repository.saveAndFlush(new Usuario(request.nome(), request.email(),
                    encoder.encode(request.senha()), Perfil.CLIENT));
        } catch (DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        }
        publisher.publishEvent(new ModuloEvento(UUID.randomUUID().toString(), "USUARIOS",
                "USUARIO_CRIADO", usuario.getId(), usuario.getNome(), Instant.now().toString(),
                usuario.getEmail()));
        return usuario;
    }

    @Transactional(readOnly = true)
    public TokenResponse login(LoginRequest request) {
        Usuario usuario = repository.findByEmailIgnoreCase(request.email().trim()).orElse(null);
        String hash = usuario != null && usuario.getSenha() != null ? usuario.getSenha() : hashFalso;
        boolean ok = encoder.matches(request.senha(), hash);
        if (usuario == null || usuario.getSenha() == null || !ok) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Credenciais invalidas.");
        }
        // Auditoria do login (so e-mail e nome; nunca senha nem token).
        publisher.publishEvent(new ModuloEvento(UUID.randomUUID().toString(), "USUARIOS",
                "LOGIN", usuario.getId(), "Login de " + usuario.getNome(), Instant.now().toString(),
                usuario.getEmail()));
        return jwt.gerar(usuario);
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        return repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Usuario do token nao existe mais."));
    }
}
