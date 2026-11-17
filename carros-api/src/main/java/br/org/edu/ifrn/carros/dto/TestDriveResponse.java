package br.org.edu.ifrn.carros.dto;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import java.time.LocalDateTime;

public record TestDriveResponse(
        Long id,
        Long carroId,
        String carro,
        Long clienteId,
        String clienteNome,
        LocalDateTime dataHora,
        LocalDateTime fim,
        StatusTestDrive status,
        LocalDateTime criadoEm
) {
    public static TestDriveResponse de(TestDrive t, String carro, String clienteNome) {
        return new TestDriveResponse(t.getId(), t.getCarroId(), carro, t.getUsuarioId(), clienteNome,
                t.getDataHora(), t.getFim(), t.getStatus(), t.getCriadoEm());
    }
}
