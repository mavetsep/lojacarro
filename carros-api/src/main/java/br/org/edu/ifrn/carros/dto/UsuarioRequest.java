package br.org.edu.ifrn.carros.dto;
import br.org.edu.ifrn.carros.model.Perfil;
import jakarta.validation.constraints.*;

// Usado apenas por ADMIN em /usuarios. senha e obrigatoria na criacao e opcional na atualizacao.
// perfil e opcional: na criacao assume CLIENT; na atualizacao mantem o atual.
public record UsuarioRequest(
        @NotBlank @Size(max = 120) String nome,
        @NotBlank @Email @Size(max = 180) String email,
        @Size(min = 8, max = 72) String senha,
        Perfil perfil
) {}
