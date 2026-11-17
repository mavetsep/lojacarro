package br.org.edu.ifrn.carros.config;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import java.time.Clock;
import java.time.ZoneId;

@Configuration
public class TempoConfig {
    /** Relogio no fuso da loja: nao depende do fuso do computador onde o sistema roda. */
    @Bean
    public Clock relogioDaLoja(@Value("${app.loja.fuso:America/Sao_Paulo}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }
}
