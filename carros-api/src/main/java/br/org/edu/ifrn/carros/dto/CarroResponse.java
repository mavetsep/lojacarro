package br.org.edu.ifrn.carros.dto;

import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.StatusCarro;

import java.math.BigDecimal;

public record CarroResponse(
        Long id,
        String marca,
        String modelo,
        Integer anoFabricacao,
        Integer anoModelo,
        String cor,
        Integer quilometragem,
        Combustivel combustivel,
        Cambio cambio,
        BigDecimal preco,
        String descricao,
        StatusCarro status,
        String fotoUrl
) {
    public static CarroResponse de(Carro c) {
        String foto = c.getFotoPrincipal() == null ? null : "/carros/" + c.getId() + "/foto";
        return new CarroResponse(c.getId(), c.getMarca(), c.getModelo(), c.getAnoFabricacao(), c.getAnoModelo(),
                c.getCor(), c.getQuilometragem(), c.getCombustivel(), c.getCambio(), c.getPreco(),
                c.getDescricao(), c.getStatus(), foto);
    }
}
