package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.UsuarioRequest;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.security.SecurityUtils;
import org.springframework.context.ApplicationEventPublisher;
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
    private final PasswordEncoder encoder;
    private final ApplicationEventPublisher publisher;

    public UsuarioService(UsuarioRepository repository, ApplicationEventPublisher publisher, PasswordEncoder encoder) {
        this.repository = repository;
        this.publisher = publisher;
        this.encoder = encoder;
    }

    private boolean podeGerenciar(Perfil perfil) {
        if (SecurityUtils.isAdmin()) return true;
        if (SecurityUtils.temPerfil("GERENTE")) return perfil == Perfil.CLIENT || perfil == Perfil.VENDEDOR;
        return perfil == Perfil.CLIENT && SecurityUtils.temPerfil("VENDEDOR");
    }

    private boolean podeCriar(Perfil perfil) {
        return podeGerenciar(perfil);
    }

    private void verificarPermissao(Perfil perfil) {
        if (!podeGerenciar(perfil))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sem permissao para este perfil.");
    }

    @Transactional(readOnly = true)
    public List<Usuario> listar() {
        return repository.findAll().stream().filter(u -> podeGerenciar(u.getPerfil())).toList();
    }

    @Transactional(readOnly = true)
    public Usuario buscar(Long id) {
        Usuario usuario = repository.findById(id).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Usuario nao encontrado."));
        verificarPermissao(usuario.getPerfil());
        return usuario;
    }

    @Transactional
    public Usuario criar(UsuarioRequest request) {
        Perfil perfil = request.perfil() == null ? Perfil.CLIENT : request.perfil();
        if (!podeCriar(perfil))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Sem permissao para cadastrar este perfil.");
        if (request.senha() == null || request.senha().isBlank())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Senha obrigatoria.");
        if (repository.existsByEmailIgnoreCase(request.email()))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");

        Usuario usuario = repository.save(new Usuario(request.nome(), request.email(),
                encoder.encode(request.senha()), perfil));
        emitir("USUARIO_CRIADO", usuario);
        return usuario;
    }

    @Transactional
    public Usuario atualizar(Long id, UsuarioRequest request) {
        Usuario usuario = buscar(id);
        if (request.perfil() != null && request.perfil() != usuario.getPerfil()) {
            if (!SecurityUtils.isAdmin())
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Apenas ADMIN altera perfis existentes.");
            if (id.equals(SecurityUtils.idAtual()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao pode alterar seu proprio perfil.");
        }
        if (repository.existsByEmailIgnoreCaseAndIdNot(request.email(), id))
            throw new ResponseStatusException(HttpStatus.CONFLICT, "E-mail ja cadastrado.");

        usuario.atualizar(request.nome(), request.email());
        if (request.senha() != null && !request.senha().isBlank())
            usuario.definirSenha(encoder.encode(request.senha()));
        if (request.perfil() != null) usuario.definirPerfil(request.perfil());
        emitir("USUARIO_ATUALIZADO", usuario);
        return usuario;
    }

    @Transactional
    public void excluir(Long id) {
        Usuario usuario = buscar(id);
        if (id.equals(SecurityUtils.idAtual()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Nao pode excluir seu proprio usuario.");
        repository.delete(usuario);
        emitir("USUARIO_EXCLUIDO", usuario);
    }

    private void emitir(String acao, Usuario usuario) {
        publisher.publishEvent(new ModuloEvento(UUID.randomUUID().toString(), "USUARIOS", acao,
                usuario.getId(), usuario.getNome(), Instant.now().toString(), SecurityUtils.emailAtual()));
    }
}
