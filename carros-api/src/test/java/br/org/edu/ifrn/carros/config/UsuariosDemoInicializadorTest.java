package br.org.edu.ifrn.carros.config;

import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario (Mockito) do inicializador de usuarios de demonstracao. */
class UsuariosDemoInicializadorTest {
    private final UsuarioRepository repository = mock(UsuarioRepository.class);
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    @Test
    @DisplayName("sem DEMO_USERS_PASSWORD (ou menor que 8 caracteres) nenhum usuario e criado")
    void semSenhaNaoCria() {
        new UsuariosDemoInicializador(repository, encoder, "").run(null);
        new UsuariosDemoInicializador(repository, encoder, "curta").run(null);

        verify(repository, never()).save(any());
    }

    @Test
    @DisplayName("grava somente quem ainda nao existe, com a senha em BCrypt")
    void gravaSoOsQueFaltam() {
        when(repository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
        when(repository.existsByEmailIgnoreCase("lucas@lojacarro.com")).thenReturn(true);

        new UsuariosDemoInicializador(repository, encoder, "senha-de-teste-1").run(null);

        ArgumentCaptor<Usuario> salvos = ArgumentCaptor.forClass(Usuario.class);
        verify(repository, times(3)).save(salvos.capture());
        assertThat(salvos.getAllValues()).extracting(Usuario::getEmail)
                .containsExactlyInAnyOrder("paulo@lojacarro.com", "brunno@lojacarro.com", "emanuel@lojacarro.com");
        assertThat(salvos.getAllValues()).allSatisfy(u -> {
            assertThat(u.getSenha()).startsWith("$2").doesNotContain("senha-de-teste-1");
            assertThat(encoder.matches("senha-de-teste-1", u.getSenha())).isTrue();
        });
        verify(repository, atLeastOnce()).existsByEmailIgnoreCase("lucas@lojacarro.com");
    }
}
