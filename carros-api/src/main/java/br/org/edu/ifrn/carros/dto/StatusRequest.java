package br.org.edu.ifrn.carros.dto;

import br.org.edu.ifrn.carros.model.StatusCarro;
import jakarta.validation.constraints.NotNull;

public record StatusRequest(@NotNull StatusCarro status) {
}
