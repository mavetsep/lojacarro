package br.org.edu.ifrn.carros.dto;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import jakarta.validation.constraints.NotNull;

public record TestDriveStatusRequest(@NotNull StatusTestDrive status) {}
