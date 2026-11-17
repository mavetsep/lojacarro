package br.org.edu.ifrn.carros.services;
import br.org.edu.ifrn.carros.dto.UsuarioRequest;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.security.SecurityUtils;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;

import org.springframework.context.ApplicationEventPublisher;
import br.org.edu.ifrn.carros.model.Perfil;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class UsuarioService {
    private final UsuarioRepository repository;
    private final ApplicationEventPublisher publisher;
    private final PasswordEncoder encoder;

    public UsuarioService(UsuarioRepository repository, ApplicationEventPublisher publisher, PasswordEncoder encoder) {
        this.repository = repository;
        this.publisher = publisher;
        this.encoder = encoder;

    }
    @Transactional(readOnly = true)
    public List<Usuario> listar() { return repository.findAll(); }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        return repository.findById(id).orElseThrow(() ->
        new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado."));
    }

    @Transactional
    public Usuario criar(UsuarioRequest request) {

        if (repository.existsByEmailIgnoreCase(request.email())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        }
        if (request.senha() == null || request.senha().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha obrigatoria.");
        }
        Perfil perfil = request.perfil() != null ? request.perfil() : Perfil.CLIENT;
        Usuario entidade = repository.save(new Usuario(request.nome(), request.email(),
                encoder.encode(request.senha()), perfil));
        emitir("USUARIO_CRIADO", entidade);
        return entidade;
    }

    @Transactional
    public Usuario atualizar(Long id, UsuarioRequest request) {

        if (repository.existsByEmailIgnoreCaseAndIdNot(request.email(), id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");
        }
        Usuario entidade = buscar(id);
        entidade.atualizar(request.nome(), request.email());
        if (request.senha() != null && !request.senha().isBlank()) {
            entidade.definirSenha(encoder.encode(request.senha()));
        }
        if (request.perfil() != null) {
            // Evita que o ultimo ADMIN se rebaixe e bloqueie a administracao.
            if (request.perfil() != entidade.getPerfil() && id.equals(SecurityUtils.idAtual())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao e possivel alterar o proprio perfil.");
            }
            entidade.definirPerfil(request.perfil());
        }
        emitir("USUARIO_ATUALIZADO", entidade);
        return entidade;
    }

    @Transactional
    public void excluir(Long id) {
        if (id.equals(SecurityUtils.idAtual())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao e possivel excluir o proprio usuario.");
        }
        Usuario entidade = buscar(id);
        repository.delete(entidade);
        emitir("USUARIO_EXCLUIDO", entidade);
    }

    private void emitir(String acao, Usuario entidade) {
        publisher.publishEvent(new ModuloEvento(
        UUID.randomUUID().toString(), "USUARIOS", acao,
        entidade.getId(), entidade.getNome(), Instant.now().toString(), SecurityUtils.emailAtual()));
    }
}
