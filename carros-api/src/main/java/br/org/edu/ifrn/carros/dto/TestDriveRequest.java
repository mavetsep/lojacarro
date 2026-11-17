package br.org.edu.ifrn.carros.dto;
import jakarta.validation.constraints.*;
import java.time.LocalDateTime;

// O cliente e identificado pelo JWT: nao existe usuarioId neste corpo.
public record TestDriveRequest(
        @NotNull @Positive Long carroId,
        @NotNull LocalDateTime dataHora
) {}
