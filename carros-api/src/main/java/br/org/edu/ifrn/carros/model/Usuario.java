package br.org.edu.ifrn.carros.model;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.Locale;

@Entity
@Table(name = "usuario")
public class Usuario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false, length = 120)
    private String nome;

    @Column(nullable = false, length = 180, unique = true)
    private String email;

    // Hash BCrypt. Nulo em usuarios antigos (sem login ate um ADMIN definir uma senha).
    @JsonIgnore
    @Column(length = 100)
    private String senha;

    // O default no banco preserva usuarios antigos como CLIENT (menor privilegio).
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) not null default 'CLIENT'")
    private Perfil perfil = Perfil.CLIENT;

    protected Usuario() {}
    public Usuario(String nome, String email, String senhaHash, Perfil perfil) {
        atualizar(nome, email);
        this.senha = senhaHash;
        this.perfil = perfil;
    }
    public void atualizar(String nome, String email) {
        this.nome = nome.trim();
        this.email = email.trim().toLowerCase(Locale.ROOT);
    }
    public void definirSenha(String senhaHash) { this.senha = senhaHash; }
    public void definirPerfil(Perfil perfil) { this.perfil = perfil; }
    public Long getId() { return id; }
    public String getNome() { return nome; }
    public String getEmail() { return email; }
    @JsonIgnore
    public String getSenha() { return senha; }
    public Perfil getPerfil() { return perfil; }
}
