package br.org.edu.ifrn.carros.model;
import jakarta.persistence.*;
import java.time.LocalDateTime;

/**
 * Cada test drive dura 30 minutos e comeca em horario cheio ou meia hora (horarios fixos).
 * Conflitos sao impedidos pelo proprio banco: a restricao UNIQUE (carro_id, slot_ativo) so vale para
 * agendamentos ATIVOS, pois slot_ativo fica nulo quando o agendamento e cancelado ou concluido
 * (o banco permite varios NULL em colunas UNIQUE). Funciona igual no MariaDB, MySQL e H2.
 */
@Entity
@Table(name = "test_drive", uniqueConstraints = @UniqueConstraint(
        name = "uk_test_drive_carro_slot", columnNames = {"carro_id", "slot_ativo"}))
public class TestDrive {
    public static final int DURACAO_MINUTOS = 30;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(nullable = false)
    private Long carroId;

    @Column(nullable = false)
    private Long usuarioId;

    // Data e hora no fuso da loja (app.loja.fuso), sem fuso gravado.
    @Column(nullable = false)
    private LocalDateTime dataHora;

    // O default no banco preserva linhas antigas como AGENDADO.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20, columnDefinition = "varchar(20) not null default 'AGENDADO'")
    private StatusTestDrive status = StatusTestDrive.AGENDADO;

    // Igual a dataHora enquanto o agendamento esta ativo; nulo depois de cancelado ou concluido.
    @Column(name = "slot_ativo")
    private LocalDateTime slotAtivo;

    private LocalDateTime criadoEm;

    protected TestDrive() {}
    public TestDrive(Long carroId, Long usuarioId, LocalDateTime dataHora, LocalDateTime criadoEm) {
        this.carroId = carroId;
        this.usuarioId = usuarioId;
        this.dataHora = dataHora;
        this.slotAtivo = dataHora;
        this.criadoEm = criadoEm;
    }

    public boolean isAtivo() { return status == StatusTestDrive.AGENDADO; }
    public void cancelar() { this.status = StatusTestDrive.CANCELADO; this.slotAtivo = null; }
    public void concluir() { this.status = StatusTestDrive.CONCLUIDO; this.slotAtivo = null; }

    public Long getId() { return id; }
    public Long getCarroId() { return carroId; }
    public Long getUsuarioId() { return usuarioId; }
    public LocalDateTime getDataHora() { return dataHora; }
    public LocalDateTime getFim() { return dataHora.plusMinutes(DURACAO_MINUTOS); }
    public StatusTestDrive getStatus() { return status; }
    public LocalDateTime getCriadoEm() { return criadoEm; }
}
