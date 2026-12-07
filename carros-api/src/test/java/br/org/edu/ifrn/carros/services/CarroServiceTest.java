package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.events.CarroEvento;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario do CarroService (status, exclusao logica e auditoria) com Mockito. */
class CarroServiceTest {
    private final CarroRepository repository = mock(CarroRepository.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private final TestDriveService testDrives = mock(TestDriveService.class);
    private final CarroService service = new CarroService(repository, publisher, testDrives);

    private Carro carro(StatusCarro inicial) {
        Carro c = new Carro("Fiat", "Uno", 2020, 2020, "Preto", 1000, null, null,
                new java.math.BigDecimal("30000"), "teste", inicial);
        when(repository.buscarComLock(1L)).thenReturn(Optional.of(c));
        return c;
    }

    @Test
    @DisplayName("marcar como VENDIDO cancela os test drives futuros e registra o evento de auditoria")
    void statusVendidoCancelaTestDrives() {
        Carro c = carro(StatusCarro.DISPONIVEL);

        service.alterarStatus(1L, StatusCarro.VENDIDO);

        assertThat(c.getStatus()).isEqualTo(StatusCarro.VENDIDO);
        verify(testDrives).cancelarFuturosDoCarro(any(), anyString());
        verify(publisher).publishEvent(any(CarroEvento.class));
    }

    @Test
    @DisplayName("voltar para DISPONIVEL nao cancela nenhum agendamento")
    void statusDisponivelNaoCancela() {
        carro(StatusCarro.RESERVADO);

        service.alterarStatus(1L, StatusCarro.DISPONIVEL);

        verify(testDrives, never()).cancelarFuturosDoCarro(any(), anyString());
    }

    @Test
    @DisplayName("exclusao e logica: o carro continua no banco, marcado como excluido")
    void exclusaoLogica() {
        Carro c = carro(StatusCarro.DISPONIVEL);

        service.excluir(1L);

        assertThat(c.isExcluido()).isTrue();
        verify(repository, never()).delete(any(Carro.class));
        verify(testDrives).cancelarFuturosDoCarro(any(), anyString());
    }

    @Test
    @DisplayName("carro inexistente ou ja excluido da 404")
    void carroInexistente() {
        when(repository.buscarComLock(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.alterarStatus(99L, StatusCarro.VENDIDO))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("404");
    }
}
