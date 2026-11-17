package br.org.edu.ifrn.carros.controllers;
import br.org.edu.ifrn.carros.dto.*;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.security.SecurityUtils;
import br.org.edu.ifrn.carros.services.AuthService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import java.net.URI;

@RestController
@RequestMapping("/auth")
public class AuthController {
    private final AuthService service;
    public AuthController(AuthService service) { this.service = service; }

    @PostMapping("/register")
    public ResponseEntity<UsuarioResponse> registrar(@Valid @RequestBody RegisterRequest request) {
        Usuario usuario = service.registrar(request);
        return ResponseEntity.created(URI.create("/auth/me")).body(UsuarioResponse.de(usuario));
    }

    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return service.login(request);
    }

    // A identidade vem do token, nunca de parametro enviado pelo cliente.
    @GetMapping("/me")
    public UsuarioResponse me() {
        return UsuarioResponse.de(service.buscar(SecurityUtils.idAtual()));
    }
}
