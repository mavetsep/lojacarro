package br.org.edu.ifrn.carros.repository;
import br.org.edu.ifrn.carros.model.StatusTestDrive;
import br.org.edu.ifrn.carros.model.TestDrive;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface TestDriveRepository extends JpaRepository<TestDrive, Long>, JpaSpecificationExecutor<TestDrive> {
    boolean existsByCarroIdAndSlotAtivo(Long carroId, LocalDateTime slotAtivo);
    boolean existsByUsuarioIdAndCarroIdAndStatusAndDataHoraAfter(Long usuarioId, Long carroId,
            StatusTestDrive status, LocalDateTime dataHora);
    List<TestDrive> findByUsuarioIdOrderByDataHoraDesc(Long usuarioId);
    List<TestDrive> findByCarroIdAndStatusAndDataHoraAfter(Long carroId, StatusTestDrive status, LocalDateTime depoisDe);

    // Trava a linha ao mudar a situacao (evita cancelar e concluir ao mesmo tempo).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from TestDrive t where t.id = :id")
    Optional<TestDrive> buscarComLock(@Param("id") Long id);
}
