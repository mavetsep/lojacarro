package br.org.edu.ifrn.carros.dto;
import br.org.edu.ifrn.carros.model.Perfil;
import br.org.edu.ifrn.carros.model.Usuario;

// Dados publicos do usuario: nunca inclui senha.
public record UsuarioResponse(Long id, String nome, String email, Perfil perfil) {
    public static UsuarioResponse de(Usuario u) {
        return new UsuarioResponse(u.getId(), u.getNome(), u.getEmail(), u.getPerfil());
    }
}
