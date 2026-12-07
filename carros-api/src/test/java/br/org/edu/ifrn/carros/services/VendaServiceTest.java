package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.VendaRequest;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.model.Venda;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.repository.VendaRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Teste unitario do VendaService com dependencias simuladas (Mockito). */
class VendaServiceTest {
    private final VendaRepository vendas = mock(VendaRepository.class);
    private final CarroRepository carros = mock(CarroRepository.class);
    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final CarroService carroService = mock(CarroService.class);
    private final ApplicationEventPublisher publisher = mock(ApplicationEventPublisher.class);
    private VendaService service;
    private final VendaRequest pedido = new VendaRequest(5L, 9L, new BigDecimal("50000.00"));

    @BeforeEach
    void criarServico() {
        service = new VendaService(vendas, publisher, carros, usuarios, carroService);
    }

    private Carro carroComStatus(StatusCarro status) {
        Carro c = mock(Carro.class);
        when(c.getStatus()).thenReturn(status);
        return c;
    }

    @Test
    @DisplayName("venda de carro disponivel marca o carro como VENDIDO")
    void vendaMarcaCarroComoVendido() {
        when(carros.existsByIdAndExcluidoFalse(5L)).thenReturn(true);
        when(usuarios.existsById(9L)).thenReturn(true);
        Carro disponivel = carroComStatus(StatusCarro.DISPONIVEL);
        when(carroService.buscarAtivo(5L)).thenReturn(disponivel);
        when(vendas.save(any(Venda.class))).thenAnswer(i -> i.getArgument(0));

        Venda venda = service.criar(pedido);

        assertThat(venda.getValor()).isEqualByComparingTo("50000.00");
        verify(carroService).alterarStatus(5L, StatusCarro.VENDIDO);
        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("carro que ja foi vendido nao pode ser vendido de novo (409)")
    void carroJaVendido() {
        when(carros.existsByIdAndExcluidoFalse(5L)).thenReturn(true);
        when(usuarios.existsById(9L)).thenReturn(true);
        Carro vendido = carroComStatus(StatusCarro.VENDIDO);
        when(carroService.buscarAtivo(5L)).thenReturn(vendido);

        assertThatThrownBy(() -> service.criar(pedido))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("409");
        verify(vendas, never()).save(any());
        verify(carroService, never()).alterarStatus(any(), any());
    }

    @Test
    @DisplayName("venda para carro inexistente ou excluido e recusada (400)")
    void carroInexistente() {
        when(carros.existsByIdAndExcluidoFalse(5L)).thenReturn(false);

        assertThatThrownBy(() -> service.criar(pedido))
                .isInstanceOf(ResponseStatusException.class).hasMessageContaining("Carro nao encontrado");
        verify(vendas, never()).save(any());
    }
}
