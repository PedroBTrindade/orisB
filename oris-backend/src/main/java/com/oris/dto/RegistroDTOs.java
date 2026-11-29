package com.oris.dto;

import com.oris.entity.RegistroEmocional.Emocao;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * DTOs para operações de registro emocional.
 */
public class RegistroDTOs {

    // DTO de entrada para criar um novo registro
    @Data
    public static class RegistroRequest {

        @NotNull(message = "Emoção é obrigatória")
        private Emocao emocao;

        // Descrição: opcional, EXCETO para HORRIVEL e RUIM (obrigatória — validado no RegistroService).
        // Máximo 500 caracteres.
        @Size(max = 500, message = "A descrição deve ter no máximo 500 caracteres")
        private String descricao;

        // Tags separadas por vírgula: "triste,sobrecarregado"
        @Size(max = 300, message = "Tags excedem o tamanho máximo")
        private String tags;

        // ID do usuário que está registrando (vem do localStorage no frontend)
        @NotNull(message = "ID do usuário é obrigatório")
        private Long usuarioId;
    }

    // DTO de saída com dados completos do registro
    @Data
    public static class RegistroResponse {
        private Long id;
        private Emocao emocao;
        private String descricao;
        private String tags;
        private boolean publico;
        private LocalDateTime registradoEm;
        private int reacaoApoiar;
        private int reacaoEmocionar;
        private int reacaoCelebrar;

        // Dados básicos do usuário dono do registro
        private String username;
        private Long usuarioId;
    }

    // DTO enviado pelo tablet (IoT simulado): apenas a emoção, sem identificação
    @Data
    public static class ReacaoDispositivoRequest {
        @NotNull(message = "Emoção é obrigatória")
        private Emocao emocao;
    }

    // DTO para adicionar uma reação a um registro público
    @Data
    public static class ReacaoRequest {
        // Tipos: APOIAR, EMOCIONAR, CELEBRAR
        @NotNull(message = "Tipo de reação é obrigatório")
        private String tipoReacao;
    }
}
