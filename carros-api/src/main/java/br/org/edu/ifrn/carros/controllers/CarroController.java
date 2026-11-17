package br.org.edu.ifrn.carros.controllers;

import br.org.edu.ifrn.carros.dto.CarroFiltro;
import br.org.edu.ifrn.carros.dto.CarroRequest;
import br.org.edu.ifrn.carros.model.Cambio;
import br.org.edu.ifrn.carros.model.Combustivel;
import br.org.edu.ifrn.carros.model.StatusCarro;
import java.math.BigDecimal;
import br.org.edu.ifrn.carros.dto.CarroResponse;
import br.org.edu.ifrn.carros.dto.StatusRequest;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.services.CarroFotoService;
import br.org.edu.ifrn.carros.services.CarroService;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.web.multipart.MultipartFile;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/carros")
public class CarroController {

    private final CarroService service;
    private final CarroFotoService fotos;

    public CarroController(CarroService service, CarroFotoService fotos) {
        this.service = service;
        this.fotos = fotos;
    }

    // Filtros opcionais, ex.: /carros?marca=Fiat&combustivel=FLEX&precoMax=50000&anoMin=2018
    @GetMapping
    public List<CarroResponse> listar(
            @RequestParam(required = false) String marca,
            @RequestParam(required = false) String modelo,
            @RequestParam(required = false) String cor,
            @RequestParam(required = false) Combustivel combustivel,
            @RequestParam(required = false) Cambio cambio,
            @RequestParam(required = false) Integer anoMin,
            @RequestParam(required = false) Integer anoMax,
            @RequestParam(required = false) BigDecimal precoMin,
            @RequestParam(required = false) BigDecimal precoMax,
            @RequestParam(required = false) Integer kmMax,
            @RequestParam(required = false) StatusCarro status
    ) {
        CarroFiltro filtro = new CarroFiltro(marca, modelo, cor, combustivel, cambio,
                anoMin, anoMax, precoMin, precoMax, kmMax, status);
        return service.listar(filtro).stream().map(CarroResponse::de).toList();
    }

    @GetMapping("/{id}")
    public CarroResponse buscar(@PathVariable Long id) {
        return CarroResponse.de(service.buscar(id));
    }

    @PostMapping
    public ResponseEntity<CarroResponse> criar(
            @Valid @RequestBody CarroRequest request
    ) {
        Carro carro = service.criar(request);

        return ResponseEntity
                .created(URI.create("/carros/" + carro.getId()))
                .body(CarroResponse.de(carro));
    }

    @PutMapping("/{id}")
    public CarroResponse atualizar(
            @PathVariable Long id,
            @Valid @RequestBody CarroRequest request
    ) {
        return CarroResponse.de(service.atualizar(id, request));
    }

    @PatchMapping("/{id}/status")
    public CarroResponse alterarStatus(
            @PathVariable Long id,
            @Valid @RequestBody StatusRequest request
    ) {
        return CarroResponse.de(service.alterarStatus(id, request.status()));
    }

    // Upload da foto principal (ADMIN). Campo multipart: "arquivo".
    @PostMapping(value = "/{id}/foto", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public CarroResponse enviarFoto(@PathVariable Long id, @RequestParam("arquivo") MultipartFile arquivo) {
        return CarroResponse.de(fotos.enviar(id, arquivo));
    }

    // Consulta publica da foto principal.
    @GetMapping("/{id}/foto")
    public ResponseEntity<Resource> foto(@PathVariable Long id) {
        CarroFotoService.Foto foto = fotos.buscar(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(foto.tipo()))
                .cacheControl(CacheControl.noCache())
                .body(foto.arquivo());
    }

    // Exclusao logica (o registro permanece no banco).
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        service.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
