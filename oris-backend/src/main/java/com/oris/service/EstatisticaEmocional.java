package com.oris.service;

import com.oris.entity.RegistroEmocional.Emocao;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * EstatisticaEmocional: cálculo único de média/proporções emocionais.
 *
 * Usado tanto para os registros do app quanto para as reações do dispositivo IoT,
 * garantindo que o admin veja a mesma régua nas duas fontes.
 *
 * Escala: HORRIVEL=1, RUIM=2, NEUTRO=3, BOM=4, OTIMO=5 (posição do enum + 1).
 * "emocaoMedia" é a emoção cujo valor é o mais próximo da média — o frontend
 * usa isso para mostrar o emoji equivalente.
 */
public final class EstatisticaEmocional {

    private EstatisticaEmocional() {}

    /**
     * @param fontes uma ou mais listas de linhas [Emocao, Long] (resultado de GROUP BY).
     *               Várias fontes são somadas (ex.: app + dispositivo = média geral).
     */
    @SafeVarargs
    public static Map<String, Object> resumir(List<Object[]>... fontes) {
        Map<String, Long> contagens = new LinkedHashMap<>();
        for (Emocao e : Emocao.values()) {
            contagens.put(e.name(), 0L);
        }

        for (List<Object[]> fonte : fontes) {
            for (Object[] linha : fonte) {
                String chave = ((Emocao) linha[0]).name();
                contagens.put(chave, contagens.get(chave) + ((Number) linha[1]).longValue());
            }
        }

        long total = 0;
        long soma = 0;
        for (Emocao e : Emocao.values()) {
            long qtd = contagens.get(e.name());
            total += qtd;
            soma += qtd * (e.ordinal() + 1);
        }

        long negativas = contagens.get("HORRIVEL") + contagens.get("RUIM");
        long neutras   = contagens.get("NEUTRO");
        long positivas = contagens.get("BOM") + contagens.get("OTIMO");

        double media = total > 0 ? (double) soma / total : 0.0;
        String emocaoMedia = null;
        if (total > 0) {
            int indice = (int) Math.round(media) - 1;
            indice = Math.max(0, Math.min(Emocao.values().length - 1, indice));
            emocaoMedia = Emocao.values()[indice].name();
        }

        Map<String, Object> resumo = new LinkedHashMap<>();
        resumo.put("total", total);
        resumo.put("contagens", contagens);
        resumo.put("positivas", positivas);
        resumo.put("neutras", neutras);
        resumo.put("negativas", negativas);
        resumo.put("pctPositivas", total > 0 ? Math.round(positivas * 100.0 / total) : 0L);
        resumo.put("pctNeutras",   total > 0 ? Math.round(neutras   * 100.0 / total) : 0L);
        resumo.put("pctNegativas", total > 0 ? Math.round(negativas * 100.0 / total) : 0L);
        resumo.put("media", Math.round(media * 100.0) / 100.0);
        resumo.put("emocaoMedia", emocaoMedia);
        return resumo;
    }
}
