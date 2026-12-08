package br.org.edu.ifrn.carros.repository;

import br.org.edu.ifrn.carros.model.Carro;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CarroRepository extends JpaRepository<Carro, Long>, JpaSpecificationExecutor<Carro> {
    boolean existsByIdAndExcluidoFalse(Long id);

    boolean existsByCodigoDemo(String codigoDemo);

    // SELECT ... FOR UPDATE: serializa quem agenda e quem altera/exclui o mesmo carro.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Carro c where c.id = :id")
    Optional<Carro> buscarComLock(@Param("id") Long id);
}
