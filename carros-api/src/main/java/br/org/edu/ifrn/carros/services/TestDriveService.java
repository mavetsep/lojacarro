package br.org.edu.ifrn.carros.services;
import br.org.edu.ifrn.carros.dto.TestDriveRequest;
import br.org.edu.ifrn.carros.dto.TestDriveResponse;
import br.org.edu.ifrn.carros.events.ModuloEvento;
import br.org.edu.ifrn.carros.model.Carro;
import br.org.edu.ifrn.carros.model.StatusCarro;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import br.org.edu.ifrn.carros.model.Usuario;
import br.org.edu.ifrn.carros.repository.CarroRepository;
import br.org.edu.ifrn.carros.repository.TestDriveRepository;
import br.org.edu.ifrn.carros.repository.UsuarioRepository;
import br.org.edu.ifrn.carros.security.SecurityUtils;
import jakarta.persistence.criteria.Predicate;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class TestDriveService {
    private final TestDriveRepository repository;
    private final ApplicationEventPublisher publisher;
    private final CarroRepository carros;
    private final UsuarioRepository usuarios;
    private final HorarioFuncionamento horario;

    public TestDriveService(TestDriveRepository repository, ApplicationEventPublisher publisher, CarroRepository carros,
                            UsuarioRepository usuarios, HorarioFuncionamento horario) {
        this.repository = repository;
        this.publisher = publisher;
        this.carros = carros;
        this.usuarios = usuarios;
        this.horario = horario;
    }

    /** CLIENT agenda para si mesmo: o dono vem sempre do JWT. */
    @Transactional
    public TestDriveResponse criar(TestDriveRequest request) {
        Long clienteId = SecurityUtils.idAtual();
        if (SecurityUtils.isFuncionario() && request.clienteId() != null)
            clienteId = request.clienteId();
        if (!SecurityUtils.isFuncionario() && request.clienteId() != null && !request.clienteId().equals(clienteId))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Cliente so pode agendar para si.");
        if (SecurityUtils.isFuncionario() && request.clienteId() == null)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Informe clienteId para agendar.");
        horario.validar(request.dataHora());   // 400 (nao acessa o banco)

        // 1) Trava a linha do carro (SELECT ... FOR UPDATE). Assim, dois pedidos para o mesmo carro
        //    ou um pedido e uma venda/exclusao do carro sao executados um de cada vez.
        Carro carro = carros.buscarComLock(request.carroId()).filter(c -> !c.isExcluido())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Carro nao encontrado."));
        if (carro.getStatus() != StatusCarro.DISPONIVEL) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este veiculo nao esta disponivel para test drive (situacao: " + carro.getStatus() + ").");
        }
        Usuario cliente = usuarios.findById(clienteId).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cliente nao encontrado."));
        if (cliente.getPerfil() != br.org.edu.ifrn.carros.model.Perfil.CLIENT)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Agendamento precisa ser para um CLIENT.");

        // Um cliente nao pode manter dois agendamentos futuros para o mesmo carro.
        if (repository.existsByUsuarioIdAndCarroIdAndStatusAndDataHoraAfter(
                cliente.getId(), carro.getId(), StatusTestDrive.AGENDADO, horario.agora())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Este cliente ja tem um test drive agendado para este veiculo.");
        }

        // 2) Verificacao amigavel...
        if (repository.existsByCarroIdAndSlotAtivo(carro.getId(), request.dataHora())) {
            throw conflitoDeHorario();
        }
        // 3) ...e a garantia final: a restricao UNIQUE (carro_id, slot_ativo) do banco.
        TestDrive salvo;
        try {
            salvo = repository.saveAndFlush(new TestDrive(carro.getId(), cliente.getId(), request.dataHora(), horario.agora()));
        } catch (DataIntegrityViolationException ex) {
            throw conflitoDeHorario();
        }
        emitir("TEST_DRIVE_AGENDADO", salvo, carro, null);
        return resposta(salvo, carro, cliente);
    }

    @Transactional(readOnly = true)
    public List<TestDriveResponse> meus() {
        return respostas(repository.findByUsuarioIdOrderByDataHoraDesc(SecurityUtils.idAtual()));
    }

    /** CLIENT so enxerga os proprios (de outro cliente responde 404, sem revelar que existe). */
    @Transactional(readOnly = true)
    public TestDriveResponse buscar(Long id) {
        return resposta(buscarAutorizado(id));
    }

    @Transactional(readOnly = true)
    public List<TestDriveResponse> listar(Long clienteId, Long carroId, LocalDate data, StatusTestDrive status) {
        Specification<TestDrive> spec = (root, query, cb) -> {
            List<Predicate> p = new ArrayList<>();
            if (clienteId != null) p.add(cb.equal(root.get("usuarioId"), clienteId));
            if (carroId != null) p.add(cb.equal(root.get("carroId"), carroId));
            if (status != null) p.add(cb.equal(root.get("status"), status));
            if (data != null) {
                p.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("dataHora"), data.atStartOfDay()));
                p.add(cb.lessThan(root.<LocalDateTime>get("dataHora"), data.plusDays(1).atStartOfDay()));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
        return respostas(repository.findAll(spec, Sort.by("dataHora", "id")));
    }

    /** CLIENT cancela o proprio (ate o horario); ADMIN cancela qualquer agendamento ativo. */
    @Transactional
    public TestDriveResponse cancelar(Long id) {
        TestDrive td = buscarParaAlterar(id);
        exigirAtivo(td);
        if (!SecurityUtils.isFuncionario() && !td.getDataHora().isAfter(horario.agora())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "O horario deste test drive ja passou e nao pode ser cancelado.");
        }
        td.cancelar();
        emitir("TEST_DRIVE_CANCELADO", td, null, null);
        return resposta(td);
    }

    /** ADMIN: AGENDADO -> CONCLUIDO ou AGENDADO -> CANCELADO. As demais transicoes sao recusadas (409). */
    @Transactional
    public TestDriveResponse alterarStatus(Long id, StatusTestDrive novo) {
        TestDrive td = buscarParaAlterar(id);
        exigirAtivo(td);
        switch (novo) {
            case AGENDADO -> throw new ResponseStatusException(HttpStatus.CONFLICT, "O agendamento ja esta AGENDADO.");
            case CANCELADO -> {
                td.cancelar();
                emitir("TEST_DRIVE_CANCELADO", td, null, "Alterado pelo administrador");
            }
            case CONCLUIDO -> {
                if (td.getDataHora().isAfter(horario.agora())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Nao e possivel concluir um test drive que ainda nao comecou.");
                }
                td.concluir();
                emitir("TEST_DRIVE_CONCLUIDO", td, null, null);
            }
        }
        return resposta(td);
    }

    /**
     * Chamado quando o carro deixa de estar DISPONIVEL (reservado, vendido ou excluido):
     * os test drives futuros ainda agendados sao cancelados, cada um com seu evento de auditoria.
     * Os registros continuam no banco (historico). Retorna quantos foram cancelados.
     */
    @Transactional
    public int cancelarFuturosDoCarro(Long carroId, String motivo) {
        List<TestDrive> futuros = repository.findByCarroIdAndStatusAndDataHoraAfter(
                carroId, StatusTestDrive.AGENDADO, horario.agora());
        for (TestDrive td : futuros) {
            td.cancelar();
            emitir("TEST_DRIVE_CANCELADO", td, null, "Cancelado automaticamente: " + motivo);
        }
        return futuros.size();
    }

    // ---------------- apoio ----------------

    private TestDrive buscarAutorizado(Long id) {
        TestDrive td = repository.findById(id).orElseThrow(TestDriveService::naoEncontrado);
        return verificarDono(td);
    }

    private TestDrive buscarParaAlterar(Long id) {
        TestDrive td = repository.buscarComLock(id).orElseThrow(TestDriveService::naoEncontrado);
        return verificarDono(td);
    }

    private static TestDrive verificarDono(TestDrive td) {
        if (!SecurityUtils.isFuncionario() && !td.getUsuarioId().equals(SecurityUtils.idAtual())) {
            throw naoEncontrado();
        }
        return td;
    }

    private static void exigirAtivo(TestDrive td) {
        if (!td.isAtivo()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "O agendamento esta " + td.getStatus() + " e nao pode mais ser alterado.");
        }
    }

    private static ResponseStatusException naoEncontrado() {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "Agendamento nao encontrado.");
    }

    private static ResponseStatusException conflitoDeHorario() {
        return new ResponseStatusException(HttpStatus.CONFLICT,
                "Este veiculo ja possui um test drive agendado neste horario. Escolha outro horario.");
    }

    private static String nomeDoCarro(Carro c) {
        if (c == null) return null;
        return c.getMarca() == null ? c.getModelo() : c.getMarca() + " " + c.getModelo();
    }

    private TestDriveResponse resposta(TestDrive td) {
        return resposta(td, carros.findById(td.getCarroId()).orElse(null), usuarios.findById(td.getUsuarioId()).orElse(null));
    }

    private TestDriveResponse resposta(TestDrive td, Carro carro, Usuario cliente) {
        return TestDriveResponse.de(td, nomeDoCarro(carro), cliente == null ? null : cliente.getNome());
    }

    private List<TestDriveResponse> respostas(List<TestDrive> lista) {
        Map<Long, Carro> mapaCarros = new HashMap<>();
        carros.findAllById(lista.stream().map(TestDrive::getCarroId).collect(Collectors.toSet()))
                .forEach(c -> mapaCarros.put(c.getId(), c));
        Map<Long, Usuario> mapaUsuarios = new HashMap<>();
        usuarios.findAllById(lista.stream().map(TestDrive::getUsuarioId).collect(Collectors.toSet()))
                .forEach(u -> mapaUsuarios.put(u.getId(), u));
        return lista.stream().map(td -> resposta(td, mapaCarros.get(td.getCarroId()), mapaUsuarios.get(td.getUsuarioId()))).toList();
    }

    private void emitir(String acao, TestDrive td, Carro carro, String detalhe) {
        if (carro == null) carro = carros.findById(td.getCarroId()).orElse(null);
        String descricao = "TestDrive " + td.getId() + " | carro " + td.getCarroId()
                + (carro == null ? "" : " (" + nomeDoCarro(carro) + ")")
                + " | cliente " + td.getUsuarioId() + " | " + td.getDataHora() + " | " + td.getStatus()
                + (detalhe == null ? "" : " | " + detalhe);
        publisher.publishEvent(new ModuloEvento(
                UUID.randomUUID().toString(), "TEST_DRIVE", acao,
                td.getId(), descricao, Instant.now().toString(), SecurityUtils.emailAtual()));
    }
}
