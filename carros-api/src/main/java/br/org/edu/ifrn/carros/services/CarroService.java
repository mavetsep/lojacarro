package br.org.edu.ifrn.carros.services;

import br.org.edu.ifrn.carros.dto.CarroFiltro;
import br.org.edu.ifrn.carros.dto.CarroRequest;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import java.math.BigDecimal;
import java.util.ArrayList;
import br.org.edu.ifrn.carros.events.CarroEvento;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.security.SecurityUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class CarroService {

    private final CarroRepository repository;
    private final ApplicationEventPublisher eventPublisher;
    private final TestDriveService testDrives;

    public CarroService(
            CarroRepository repository,
            ApplicationEventPublisher eventPublisher,
            TestDriveService testDrives
    ) {
        this.repository = repository;
        this.eventPublisher = eventPublisher;
        this.testDrives = testDrives;
    }

    /** Publico ve somente carros DISPONIVEIS; ADMIN ve todos (exceto excluidos logicamente). */
    @Transactional(readOnly = true)
    public List<Carro> listar(CarroFiltro f) {
        Specification<Carro> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            p.add(cb.isFalse(root.get("excluido")));
            // Somente ADMIN pode listar por outro status; o publico sempre ve DISPONIVEL.
            if (!SecurityUtils.isAdmin()) {
                p.add(cb.equal(root.get("status"), StatusCarro.DISPONIVEL));
            } else if (f.status() != null) {
                p.add(cb.equal(root.get("status"), f.status()));
            }
            if (temTexto(f.marca())) p.add(cb.equal(cb.lower(root.get("marca")), f.marca().trim().toLowerCase()));
            if (temTexto(f.modelo())) p.add(cb.like(cb.lower(root.get("modelo")), "%" + escapar(f.modelo()) + "%", '\\'));
            if (temTexto(f.cor())) p.add(cb.equal(cb.lower(root.get("cor")), f.cor().trim().toLowerCase()));
            if (f.combustivel() != null) p.add(cb.equal(root.get("combustivel"), f.combustivel()));
            if (f.cambio() != null) p.add(cb.equal(root.get("cambio"), f.cambio()));
            if (f.anoMin() != null) p.add(cb.greaterThanOrEqualTo(root.<Integer>get("anoFabricacao"), f.anoMin()));
            if (f.anoMax() != null) p.add(cb.lessThanOrEqualTo(root.<Integer>get("anoFabricacao"), f.anoMax()));
            if (f.precoMin() != null) p.add(cb.greaterThanOrEqualTo(root.<BigDecimal>get("preco"), f.precoMin()));
            if (f.precoMax() != null) p.add(cb.lessThanOrEqualTo(root.<BigDecimal>get("preco"), f.precoMax()));
            if (f.kmMax() != null) p.add(cb.lessThanOrEqualTo(root.<Integer>get("quilometragem"), f.kmMax()));
            return cb.and(p.toArray(new Predicate[0]));
        };
        return repository.findAll(spec, Sort.by("id"));
    }

    private static boolean temTexto(String s) {
        return s != null && !s.isBlank();
    }

    // Evita que % e _ digitados pelo usuario funcionem como curingas do LIKE.
    private static String escapar(String s) {
        return s.trim().toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    /** Consulta publica: carro excluido ou nao disponivel aparece como inexistente (404), exceto para ADMIN. */
    @Transactional(readOnly = true)
    public Carro buscar(Long id) {
        Carro carro = buscarAtivo(id);
        if (!visivel(carro)) {
            throw naoEncontrado();
        }
        return carro;
    }

    /** Uso interno/administrativo: qualquer carro que nao foi excluido logicamente. */
    @Transactional(readOnly = true)
    public Carro buscarAtivo(Long id) {
        return repository.findById(id)
                .filter(c -> !c.isExcluido())
                .orElseThrow(CarroService::naoEncontrado);
    }

    @Transactional
    public Carro criar(CarroRequest request) {
        validarAnos(request);
        Carro carro = repository.save(new Carro(
                request.marca(), request.modelo(), request.anoFabricacao(), request.anoModelo(),
                request.cor(), request.quilometragem(), request.combustivel(), request.cambio(),
                request.preco(), request.descricao(), request.status()));

        emitirEvento("CARRO_CRIADO", carro, null);

        return carro;
    }

    @Transactional
    public Carro atualizar(Long id, CarroRequest request) {
        validarAnos(request);
        Carro carro = buscarAtivoComLock(id);

        carro.atualizar(
                request.marca(), request.modelo(), request.anoFabricacao(), request.anoModelo(),
                request.cor(), request.quilometragem(), request.combustivel(), request.cambio(),
                request.preco(), request.descricao());

        String detalhe = null;
        if (request.status() != null && request.status() != carro.getStatus()) {
            detalhe = "Status: " + carro.getStatus() + " -> " + request.status();
            carro.alterarStatus(request.status());
            cancelarTestDrivesSeIndisponivel(carro);
        }

        emitirEvento("CARRO_ATUALIZADO", carro, detalhe);

        return carro;
    }

    @Transactional
    public Carro alterarStatus(Long id, StatusCarro novo) {
        Carro carro = buscarAtivoComLock(id);
        StatusCarro anterior = carro.getStatus();
        carro.alterarStatus(novo);
        cancelarTestDrivesSeIndisponivel(carro);
        emitirEvento("CARRO_STATUS_ALTERADO", carro, "Status: " + anterior + " -> " + novo);
        return carro;
    }

    /** Exclusao logica: o registro continua no banco e o historico de auditoria e preservado. */
    @Transactional
    public void excluir(Long id) {
        Carro carro = buscarAtivoComLock(id);
        carro.excluirLogicamente();
        testDrives.cancelarFuturosDoCarro(carro.getId(), "veiculo excluido");
        emitirEvento("CARRO_EXCLUIDO", carro, "Exclusao logica");
    }

    // Carro vendido ou reservado nao recebe test drive: os agendamentos futuros sao cancelados (com auditoria).
    private void cancelarTestDrivesSeIndisponivel(Carro carro) {
        if (carro.getStatus() != StatusCarro.DISPONIVEL) {
            testDrives.cancelarFuturosDoCarro(carro.getId(), "veiculo " + carro.getStatus());
        }
    }

    private Carro buscarAtivoComLock(Long id) {
        return repository.buscarComLock(id)
                .filter(c -> !c.isExcluido())
                .orElseThrow(CarroService::naoEncontrado);
    }

    private boolean visivel(Carro carro) {
        return carro.getStatus() == StatusCarro.DISPONIVEL || SecurityUtils.isAdmin();
    }

    private static void validarAnos(CarroRequest r) {
        if (r.anoModelo() < r.anoFabricacao() || r.anoModelo() > r.anoFabricacao() + 1) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Ano do modelo deve ser igual ou 1 ano maior que o ano de fabricacao.");
        }
    }

    private static ResponseStatusException naoEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Carro não encontrado.");
    }

    void emitirEvento(String acao, Carro carro, String detalhe) {
        eventPublisher.publishEvent(
                new CarroEvento(
                        UUID.randomUUID().toString(),
                        acao,
                        carro.getId(),
                        carro.getMarca() == null ? carro.getModelo() : carro.getMarca() + " " + carro.getModelo(),
                        carro.getAnoFabricacao(),
                        carro.getPreco(),
                        Instant.now().toString(),
                        SecurityUtils.emailAtual(),
                        detalhe
                )
        );
    }
}
