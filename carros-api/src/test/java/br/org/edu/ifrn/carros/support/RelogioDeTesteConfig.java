package br.org.edu.ifrn.carros.support;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;

/** Relogio fixo: segunda-feira, 07/01/2030, 10:00 (fuso da loja), para os horarios dos testes serem previsiveis. */
@TestConfiguration
public class RelogioDeTesteConfig {
    public static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");

    @Bean
    @Primary
    public Clock relogioFixo() {
        return Clock.fixed(Instant.parse("2030-01-07T13:00:00Z"), FUSO);
    }
}
