package br.org.edu.ifrn.carros.dto;
import jakarta.validation.constraints.*;

// Cadastro publico: nao ha campo de perfil; o perfil e sempre CLIENT.
public record RegisterRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 180) String email,
        @NotBlank @Size(min = 8, max = 72) String senha
) {}
