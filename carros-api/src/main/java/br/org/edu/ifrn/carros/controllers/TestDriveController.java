package br.org.edu.ifrn.carros.controllers;
import br.org.edu.ifrn.carros.dto.TestDriveRequest;
import br.org.edu.ifrn.carros.dto.TestDriveResponse;
import br.org.edu.ifrn.carros.dto.TestDriveStatusRequest;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.services.TestDriveService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/test-drives")
public class TestDriveController {
    private final TestDriveService service;
    public TestDriveController(TestDriveService service) { this.service = service; }

    // CLIENT: agenda para si mesmo (o cliente vem do JWT).
    @PostMapping
    public ResponseEntity<TestDriveResponse> criar(@Valid @RequestBody TestDriveRequest request) {
        TestDriveResponse salvo = service.criar(request);
        return ResponseEntity.created(URI.create("/test-drives/" + salvo.id())).body(salvo);
    }

    // CLIENT: seus agendamentos.
    @GetMapping("/meus")
    public List<TestDriveResponse> meus() { return service.meus(); }

    // CLIENT (somente os proprios) ou ADMIN.
    @GetMapping("/{id}")
    public TestDriveResponse buscar(@PathVariable Long id) { return service.buscar(id); }

    // CLIENT (somente os proprios) ou ADMIN.
    @PatchMapping("/{id}/cancelar")
    public TestDriveResponse cancelar(@PathVariable Long id) { return service.cancelar(id); }

    // ADMIN: todos, com filtros opcionais (clienteId, carroId, data=yyyy-MM-dd, status).
    @GetMapping
    public List<TestDriveResponse> listar(
            @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) Long carroId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam(required = false) StatusTestDrive status) {
        return service.listar(clienteId, carroId, data, status);
    }

    // ADMIN: AGENDADO -> CONCLUIDO ou CANCELADO.
    @PatchMapping("/{id}/status")
    public TestDriveResponse alterarStatus(@PathVariable Long id, @Valid @RequestBody TestDriveStatusRequest request) {
        return service.alterarStatus(id, request.status());
    }
}
