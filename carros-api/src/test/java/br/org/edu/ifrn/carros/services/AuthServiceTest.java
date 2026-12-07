package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.LoginRequest;
import br.org.edu.ifrn.carros.dto.RegisterRequest;
import br.org.edu.ifrn.carros.dto.TokenResponse;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario do AuthService: repositorio, JWT e publicador de eventos sao simulados (Mockito). */
class AuthServiceTest {
    private final UsuarioRepository repository = mock(UsuarioRepository.class);
    private final JwtService jwt = mock(JwtService.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final PasswordEncoder encoder = new BCryptPasswordEncoder();
    private AuthService service;

    @BeforeEach
    void criarServico() {
        service = new AuthService(repository, encoder, jwt, publisher);
    }

    private Usuario usuarioComSenha(String senha) {
        Usuario u = mock(Usuario.class);
        when(u.getId()).thenReturn(7L);
        when(u.getNome()).thenReturn("Ana");
        when(u.getEmail()).thenReturn("ana@teste.local");
        when(u.getSenha()).thenReturn(encoder.encode(senha));
        return u;
    }

    @Test
    @DisplayName("cadastro publico cria sempre um CLIENT, com senha em BCrypt, e registra o evento de auditoria")
    void cadastroCriaClienteComSenhaCriptografada() {
        when(repository.existsByEmailIgnoreCase("ana@teste.local")).thenReturn(false);
        when(repository.saveAndFlush(any(Usuario.class))).thenAnswer(i -> i.getArgument(0));

        Usuario salvo = service.registrar(new RegisterRequest("Ana", "ana@teste.local", "senha-forte-123"));

        assertThat(salvo.getPerfil()).isEqualTo(Perfil.CLIENT);
        assertThat(salvo.getSenha()).isNotEqualTo("senha-forte-123").startsWith("$2");
        ArgumentCaptor<ModuloEvento> evento = ArgumentCaptor.forClass(ModuloEvento.class);
        verify(publisher).publishEvent(evento.capture());
        assertThat(evento.getValue().acao()).isEqualTo("USUARIO_CRIADO");
        assertThat(evento.getValue().modulo()).isEqualTo("USUARIOS");
    }

    @Test
    @DisplayName("cadastro com e-mail ja usado e recusado com 409 e nao grava nada")
    void cadastroComEmailDuplicado() {
        when(repository.existsByEmailIgnoreCase("ana@teste.local")).thenReturn(true);

        assertThatThrownBy(() -> service.registrar(new RegisterRequest("Ana", "ana@teste.local", "senha-forte-123")))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("409");
        verify(repository, never()).saveAndFlush(any());
        verify(publisher, never()).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("login com a senha certa devolve o token e registra o evento LOGIN sem a senha")
    void loginValido() {
        Usuario ana = usuarioComSenha("senha-forte-123");
        TokenResponse token = new TokenResponse("jwt-de-teste", "Bearer", Instant.now());
        when(repository.findByEmailIgnoreCase("ana@teste.local")).thenReturn(Optional.of(ana));
        when(jwt.gerar(ana)).thenReturn(token);

        TokenResponse resposta = service.login(new LoginRequest("ana@teste.local", "senha-forte-123"));

        assertThat(resposta).isSameAs(token);
        ArgumentCaptor<ModuloEvento> evento = ArgumentCaptor.forClass(ModuloEvento.class);
        verify(publisher).publishEvent(evento.capture());
        assertThat(evento.getValue().acao()).isEqualTo("LOGIN");
        assertThat(evento.getValue().toString()).doesNotContain("senha-forte-123").doesNotContain("jwt-de-teste");
    }

    @Test
    @DisplayName("login com senha errada ou e-mail inexistente da 401 com a mesma mensagem")
    void loginInvalido() {
        Usuario ana = usuarioComSenha("senha-forte-123");
        when(repository.findByEmailIgnoreCase("ana@teste.local")).thenReturn(Optional.of(ana));
        when(repository.findByEmailIgnoreCase("ninguem@teste.local")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new LoginRequest("ana@teste.local", "errada-999")))
                .hasMessageContaining("401").hasMessageContaining("Credenciais invalidas.");
        assertThatThrownBy(() -> service.login(new LoginRequest("ninguem@teste.local", "qualquer-123")))
                .hasMessageContaining("401").hasMessageContaining("Credenciais invalidas.");
        verify(publisher, never()).publishEvent(any(Object.class));
    }
}
