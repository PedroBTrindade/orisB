package com.oris.service;

import com.oris.entity.Usuario;
import com.oris.repository.ReacaoDispositivoRepository;
import com.oris.repository.RegistroEmocionalRepository;
import com.oris.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * RelatorioService: dados das telas de Relatórios do painel admin.
 *
 * PRIVACIDADE: tudo aqui é AGREGADO e ANÔNIMO — contagens, médias e séries por dia.
 * Nenhum relatório devolve nome de usuário, descrição de registro ou qualquer ligação
 * entre uma emoção e quem a registrou (conforme a proposta do projeto).
 */
@Service
@RequiredArgsConstructor
public class RelatorioService {

    private final RegistroEmocionalRepository registroRepository;
    private final ReacaoDispositivoRepository reacaoRepository;
    private final UsuarioRepository usuarioRepository;

    /** Limita o período pedido (1 dia a ~10 anos). 3650 equivale a "todos os períodos". */
    private static int limitar(int dias) {
        return Math.max(1, Math.min(dias, 3650));
    }

    /** Início do período: hoje + (dias - 1) anteriores, à meia-noite. */
    private static LocalDateTime inicioDoPeriodo(int dias) {
        return LocalDate.now().minusDays(dias - 1L).atStartOfDay();
    }

    /**
     * Relatório de emoções (também alimenta Tendências e Exportação):
     *  - resumos (média, positivas/neutras/negativas) do app, do tablet e geral
     *  - série diária por emoção (app e tablet)
     *  - tags mais usadas
     */
    public Map<String, Object> relatorioEmocoes(int diasPedidos) {
        int dias = limitar(diasPedidos);
        LocalDateTime inicio = inicioDoPeriodo(dias);

        List<Object[]> app = registroRepository.contarPorEmocaoDesde(inicio);
        List<Object[]> iot = reacaoRepository.contarPorEmocaoDesde(inicio);

        // data -> fonte ("app"/"dispositivo") -> emoção -> quantidade
        Map<String, Map<String, Map<String, Long>>> serie = new TreeMap<>();
        adicionarSerie(serie, registroRepository.contarPorDiaEEmocao(inicio), "app");
        adicionarSerie(serie, reacaoRepository.contarPorDiaEEmocao(inicio), "dispositivo");

        List<Map<String, Object>> porDia = new ArrayList<>();
        for (Map.Entry<String, Map<String, Map<String, Long>>> entrada : serie.entrySet()) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("data", entrada.getKey());
            item.put("app", entrada.getValue().getOrDefault("app", new HashMap<String, Long>()));
            item.put("dispositivo", entrada.getValue().getOrDefault("dispositivo", new HashMap<String, Long>()));
            porDia.add(item);
        }

        // Tags mais usadas (só as tags, sem autor)
        Map<String, Long> contagemTags = new HashMap<>();
        for (String linha : registroRepository.listarTagsDesde(inicio)) {
            for (String parte : linha.split(",")) {
                String tag = parte.trim();
                if (!tag.isEmpty()) {
                    contagemTags.merge(tag, 1L, Long::sum);
                }
            }
        }
        List<Map<String, Object>> topTags = contagemTags.entrySet().stream()
            .sorted(Map.Entry.<String, Long>comparingByValue().reversed())
            .limit(10)
            .map(e -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("tag", e.getKey());
                m.put("qtd", e.getValue());
                return m;
            })
            .collect(Collectors.toList());

        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("dias", dias);
        resultado.put("inicio", inicio.toLocalDate().toString());
        resultado.put("fim", LocalDate.now().toString());
        resultado.put("app", EstatisticaEmocional.resumir(app));
        resultado.put("dispositivo", EstatisticaEmocional.resumir(iot));
        resultado.put("geral", EstatisticaEmocional.resumir(app, iot));
        resultado.put("porDia", porDia);
        resultado.put("tags", topTags);
        return resultado;
    }

    private void adicionarSerie(Map<String, Map<String, Map<String, Long>>> serie,
                                List<Object[]> linhas, String fonte) {
        for (Object[] linha : linhas) {
            String data = String.valueOf(linha[0]);        // "2026-12-01"
            String emocao = String.valueOf(linha[1]);
            long qtd = ((Number) linha[2]).longValue();
            serie.computeIfAbsent(data, k -> new HashMap<>())
                 .computeIfAbsent(fonte, k -> new HashMap<>())
                 .put(emocao, qtd);
        }
    }

    /**
     * Relatório de usuários: engajamento em números (sem nomes).
     * Ativo = usou o sistema nos últimos DIAS_PARA_INATIVAR dias (mesma regra do dashboard).
     */
    public Map<String, Object> relatorioUsuarios(int diasPedidos) {
        int dias = limitar(diasPedidos);
        LocalDateTime inicio = inicioDoPeriodo(dias);
        LocalDateTime limiteAtividade = LocalDateTime.now().minusDays(AdminService.DIAS_PARA_INATIVAR);

        List<Usuario> usuarios = usuarioRepository.findAll().stream()
            .filter(u -> !u.isAdmin() && !u.isDispositivo())
            .collect(Collectors.toList());

        Map<Long, Long> registrosPorUsuario = new HashMap<>();
        for (Object[] linha : registroRepository.contarPorUsuarioDesde(inicio)) {
            registrosPorUsuario.put(((Number) linha[0]).longValue(), ((Number) linha[1]).longValue());
        }

        long total = usuarios.size();
        long ativos = 0, banidos = 0, publicas = 0, novos = 0, participantes = 0, totalRegistros = 0;
        long faixa0 = 0, faixa1a5 = 0, faixa6a15 = 0, faixa16mais = 0;

        for (Usuario u : usuarios) {
            if (u.getUltimoAcesso() != null && u.getUltimoAcesso().isAfter(limiteAtividade)) ativos++;
            if (!u.isAtivo()) banidos++;
            if (u.isContaPublica()) publicas++;
            if (u.getCriadoEm() != null && !u.getCriadoEm().isBefore(inicio)) novos++;

            long qtd = registrosPorUsuario.getOrDefault(u.getId(), 0L);
            totalRegistros += qtd;
            if (qtd > 0) participantes++;
            if (qtd == 0) faixa0++;
            else if (qtd <= 5) faixa1a5++;
            else if (qtd <= 15) faixa6a15++;
            else faixa16mais++;
        }

        List<Map<String, Object>> faixas = new ArrayList<>();
        faixas.add(faixa("Nenhum registro", faixa0));
        faixas.add(faixa("1 a 5 registros", faixa1a5));
        faixas.add(faixa("6 a 15 registros", faixa6a15));
        faixas.add(faixa("16 ou mais", faixa16mais));

        Map<String, Object> resultado = new LinkedHashMap<>();
        resultado.put("dias", dias);
        resultado.put("inicio", inicio.toLocalDate().toString());
        resultado.put("fim", LocalDate.now().toString());
        resultado.put("totalUsuarios", total);
        resultado.put("ativos", ativos);
        resultado.put("inativos", total - ativos);
        resultado.put("banidos", banidos);
        resultado.put("contasPublicas", publicas);
        resultado.put("contasPrivadas", total - publicas);
        resultado.put("novosNoPeriodo", novos);
        resultado.put("participantes", participantes);
        resultado.put("registrosNoPeriodo", totalRegistros);
        resultado.put("mediaRegistrosPorParticipante",
            participantes > 0 ? Math.round(totalRegistros * 10.0 / participantes) / 10.0 : 0.0);
        resultado.put("faixas", faixas);
        resultado.put("diasParaInativar", AdminService.DIAS_PARA_INATIVAR);
        return resultado;
    }

    private Map<String, Object> faixa(String nome, long qtd) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("faixa", nome);
        m.put("qtd", qtd);
        return m;
    }
}
