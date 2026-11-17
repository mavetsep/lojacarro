package br.org.edu.ifrn.carros.dto;
import java.time.Instant;

public record TokenResponse(String token, String tipo, Instant expiraEm) {}
