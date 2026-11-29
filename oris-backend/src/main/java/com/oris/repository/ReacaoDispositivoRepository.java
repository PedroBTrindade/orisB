package com.oris.repository;

import com.oris.entity.ReacaoDispositivo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ReacaoDispositivoRepository: acesso às reações enviadas pelo tablet (IoT simulado).
 */
@Repository
public interface ReacaoDispositivoRepository extends JpaRepository<ReacaoDispositivo, Long> {

    // Contagem por emoção a partir de uma data. Retorna linhas [Emocao, Long].
    @Query("SELECT r.emocao, COUNT(r) FROM ReacaoDispositivo r WHERE r.registradoEm >= :inicio GROUP BY r.emocao")
    List<Object[]> contarPorEmocaoDesde(@Param("inicio") LocalDateTime inicio);
}
