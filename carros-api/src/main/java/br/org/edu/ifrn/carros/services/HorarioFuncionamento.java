package br.org.edu.ifrn.carros.services;
import br.org.edu.ifrn.carros.model.TestDrive;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

/** Regras de data e horario dos test drives (todas configuraveis em app.test-drive.*). */
@Component
public class HorarioFuncionamento {
    private final Clock relogio;
    private final LocalTime abertura;
    private final LocalTime fechamento;
    private final Set<DayOfWeek> dias;
    private final int antecedenciaMaximaDias;

    public HorarioFuncionamento(Clock relogio,
                                @Value("${app.test-drive.abertura:09:00}") String abertura,
                                @Value("${app.test-drive.fechamento:18:00}") String fechamento,
                                @Value("${app.test-drive.dias:MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY,SATURDAY}") String dias,
                                @Value("${app.test-drive.antecedencia-maxima-dias:90}") int antecedenciaMaximaDias) {
        this.relogio = relogio;
        this.abertura = LocalTime.parse(abertura.trim());
        this.fechamento = LocalTime.parse(fechamento.trim());
        this.dias = Arrays.stream(dias.split(",")).map(String::trim).filter(s -> !s.isEmpty())
                .map(DayOfWeek::valueOf).collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
        this.antecedenciaMaximaDias = antecedenciaMaximaDias;
        if (!this.abertura.isBefore(this.fechamento) || this.dias.isEmpty()) {
            throw new IllegalStateException("Horario de funcionamento invalido em app.test-drive.*");
        }
    }

    public LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }

    /** Lanca 400 com mensagem clara se o horario nao puder receber um test drive. */
    public void validar(LocalDateTime dataHora) {
        if (dataHora.getSecond() != 0 || dataHora.getNano() != 0 || dataHora.getMinute() % TestDrive.DURACAO_MINUTOS != 0) {
            recusar("Os test drives duram 30 minutos e comecam em horario cheio ou meia hora (ex.: 10:00 ou 10:30).");
        }
        LocalDateTime agora = agora();
        if (!dataHora.isAfter(agora)) {
            recusar("A data e o horario do test drive devem ser futuros.");
        }
        if (dataHora.isAfter(agora.plusDays(antecedenciaMaximaDias))) {
            recusar("O test drive pode ser agendado com no maximo " + antecedenciaMaximaDias + " dias de antecedencia.");
        }
        if (!dias.contains(dataHora.getDayOfWeek())) {
            recusar("A loja nao realiza test drives neste dia da semana. Dias de atendimento: " + dias + ".");
        }
        LocalTime inicio = dataHora.toLocalTime();
        LocalTime fim = inicio.plusMinutes(TestDrive.DURACAO_MINUTOS);
        if (inicio.isBefore(abertura) || fim.isAfter(fechamento) || fim.isBefore(inicio)) {
            recusar("Horario fora do expediente (" + abertura + " as " + fechamento + "). O ultimo test drive comeca as "
                    + fechamento.minusMinutes(TestDrive.DURACAO_MINUTOS) + ".");
        }
    }

    private static void recusar(String mensagem) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, mensagem);
    }
}
