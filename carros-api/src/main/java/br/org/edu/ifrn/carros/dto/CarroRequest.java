package br.org.edu.ifrn.carros.dto;

import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.StatusCarro;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record CarroRequest(

        @NotBlank @Size(max = 80)
        String marca,

        @NotBlank @Size(max = 120)
        String modelo,

        @NotNull @Min(1886) @Max(2100)
        Integer anoFabricacao,

        @NotNull @Min(1886) @Max(2101)
        Integer anoModelo,

        @NotBlank @Size(max = 40)
        String cor,

        @NotNull @Min(0) @Max(5000000)
        Integer quilometragem,

        @NotNull
        Combustivel combustivel,

        @NotNull
        Cambio cambio,

        @NotNull @DecimalMin("0.00") @Digits(integer = 10, fraction = 2)
        BigDecimal preco,

        @Size(max = 1000)
        String descricao,

        // Opcional: se ausente, o carro novo fica DISPONIVEL e o atualizado mantem o status atual.
        StatusCarro status
) {
}
