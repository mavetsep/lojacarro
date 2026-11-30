package br.org.edu.ifrn.carros.services;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Teste unitario puro das regras de data e horario (sem Spring e sem banco). */
class HorarioFuncionamentoTest {
    // 07/01/2030 (segunda-feira), 10:00 em Sao Paulo
    private final Clock relogio = Clock.fixed(Instant.parse("2030-01-07T13:00:00Z"), ZoneId.of("America/Sao_Paulo"));
    private final HorarioFuncionamento horario = new HorarioFuncionamento(relogio, "09:00", "18:00",
            "MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY", 90);

    private static LocalDateTime em(int dia, int hora, int minuto) {
        return LocalDateTime.of(2030, 1, dia, hora, minuto);
    }

    @Test
    @DisplayName("agora() usa o fuso da loja, nao o do computador")
    void agoraNoFusoDaLoja() {
        assertThat(horario.agora()).isEqualTo(em(7, 10, 0));
    }

    @Test
    @DisplayName("aceita horario futuro, cheio ou meia hora, em dia e expediente validos")
    void aceitaHorarioValido() {
        assertThatCode(() -> horario.validar(em(8, 9, 0))).doesNotThrowAnyException();
        assertThatCode(() -> horario.validar(em(8, 17, 30))).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("recusa passado, momento atual, minutos quebrados, domingo, fora do expediente e antecedencia excessiva")
    void recusaHorariosInvalidos() {
        assertThatThrownBy(() -> horario.validar(em(7, 10, 0))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(em(7, 9, 0))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(em(8, 10, 10))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(em(13, 10, 0))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(em(8, 8, 30))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(em(8, 18, 0))).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> horario.validar(LocalDateTime.of(2030, 6, 10, 10, 0))).isInstanceOf(ResponseStatusException.class);
    }

    @Test
    @DisplayName("configuracao invalida (abertura depois do fechamento) impede a criacao")
    void configuracaoInvalida() {
        assertThatThrownBy(() -> new HorarioFuncionamento(relogio, "18:00", "09:00", "MONDAY", 90))
                .isInstanceOf(IllegalStateException.class);
    }
}
