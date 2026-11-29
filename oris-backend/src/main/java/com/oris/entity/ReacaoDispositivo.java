package com.oris.entity;

import com.oris.entity.RegistroEmocional.Emocao;
import jakarta.persistence.*;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Entidade ReacaoDispositivo: uma "reação" enviada pelo tablet (simulação de IoT).
 *
 * É anônima por natureza: guarda apenas a emoção e o momento, sem vínculo com usuário.
 * Alimenta o dashboard do admin (média e proporção de reações positivas/negativas).
 */
@Entity
@Table(name = "reacoes_dispositivo")
@Data
@NoArgsConstructor
public class ReacaoDispositivo {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Emocao emocao;

    @Column(nullable = false)
    private LocalDateTime registradoEm = LocalDateTime.now();
}
