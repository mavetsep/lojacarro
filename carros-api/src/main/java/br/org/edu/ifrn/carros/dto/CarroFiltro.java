package br.org.edu.ifrn.carros.dto;

import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.StatusCarro;

import java.math.BigDecimal;

/** Filtros opcionais da listagem de carros. Todos podem ser nulos. */
public record CarroFiltro(
        String marca,
        String modelo,
        String cor,
        Combustivel combustivel,
        Cambio cambio,
        Integer anoMin,
        Integer anoMax,
        BigDecimal precoMin,
        BigDecimal precoMax,
        Integer kmMax,
        StatusCarro status   // so tem efeito para ADMIN; o publico sempre ve apenas DISPONIVEL
) {
}
