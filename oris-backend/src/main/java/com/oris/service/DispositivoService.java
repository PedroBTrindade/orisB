package com.oris.service;

import com.oris.entity.ReacaoDispositivo;
import com.oris.entity.RegistroEmocional.Emocao;
import com.oris.repository.ConfiguracaoSistemaRepository;
import com.oris.repository.ReacaoDispositivoRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * DispositivoService: regras do dispositivo IoT simulado (tablet de reações).
 *
 * Responsabilidades:
 *  - Salvar reações anônimas enviadas pelo tablet
 *  - Gerar o resumo (média + positivas/negativas) mostrado na aba "Reações" do admin
 */
@Service
@RequiredArgsConstructor
public class DispositivoService {

    private final ReacaoDispositivoRepository reacaoRepository;
    private final ConfiguracaoSistemaRepository configRepository;

    /**
     * Salva uma reação. Respeita as mesmas travas do sistema (manutenção / registros desabilitados).
     */
    public void registrarReacao(Emocao emocao) {
        configRepository.findById(1L).ifPresent(config -> {
            if (config.isModoManutencao()) {
                throw new RuntimeException("O sistema está temporariamente em manutenção.");
            }
            if (!config.isRegistrosHabilitados()) {
                throw new RuntimeException("O registro de emoções está temporariamente desabilitado.");
            }
        });

        ReacaoDispositivo reacao = new ReacaoDispositivo();
        reacao.setEmocao(emocao);
        reacao.setRegistradoEm(LocalDateTime.now());
        reacaoRepository.save(reacao);
    }

    /**
     * Resumo das reações do tablet.
     * @param periodo "hoje", "semana" (7 dias corridos) ou "tudo"
     */
    public Map<String, Object> resumo(String periodo) {
        return EstatisticaEmocional.resumir(
            reacaoRepository.contarPorEmocaoDesde(inicioDoPeriodo(periodo))
        );
    }

    /** Converte o nome do período em data inicial. Valor desconhecido = "tudo". */
    public static LocalDateTime inicioDoPeriodo(String periodo) {
        if ("hoje".equalsIgnoreCase(periodo)) {
            return LocalDate.now().atStartOfDay();
        }
        if ("semana".equalsIgnoreCase(periodo)) {
            return LocalDate.now().minusDays(6).atStartOfDay();
        }
        return LocalDateTime.of(2000, 1, 1, 0, 0);
    }
}
