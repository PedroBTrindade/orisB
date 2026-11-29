package com.oris.service;

import com.oris.entity.ConfiguracaoSistema;
import com.oris.entity.Usuario;
import com.oris.repository.ConfiguracaoSistemaRepository;
import com.oris.repository.ReacaoDispositivoRepository;
import com.oris.repository.RegistroEmocionalRepository;
import com.oris.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AdminService: lógica exclusiva do painel administrativo do ORIS.
 *
 * Responsabilidades:
 *  - Gerar dados do dashboard (stats gerais)
 *  - Gerenciar usuários (banir, readmitir)
 *  - Controlar configurações do sistema (manutenção, registros)
 *  - Gerar relatórios e tendências semanais
 */
@Service
@RequiredArgsConstructor
public class AdminService {

    private final UsuarioRepository usuarioRepository;
    private final RegistroEmocionalRepository registroRepository;
    private final ConfiguracaoSistemaRepository configRepository;
    private final ReacaoDispositivoRepository reacaoDispositivoRepository;

    /**
     * Dias sem uso para o usuário ser considerado INATIVO.
     * Qualquer novo uso (login, abrir o app, registrar emoção) volta a contá-lo como ativo.
     */
    public static final int DIAS_PARA_INATIVAR = 3;

    /** Usuários "de verdade": exclui o admin e a conta do dispositivo IoT. */
    private static boolean ehUsuarioComum(Usuario u) {
        return !u.isAdmin() && !u.isDispositivo();
    }

    /** Ativo = usou o sistema nos últimos DIAS_PARA_INATIVAR dias. */
    private static boolean estaAtivo(Usuario u, LocalDateTime limite) {
        return u.getUltimoAcesso() != null && u.getUltimoAcesso().isAfter(limite);
    }

    /**
     * Retorna dados do dashboard administrativo.
     * Taxa de atividade: usuários ativos (usaram nos últimos 3 dias) / total de usuários.
     * Médias emocionais: últimos 7 dias, separadas por fonte (app, dispositivo IoT) e geral.
     */
    public Map<String, Object> getDashboardStats() {
        LocalDateTime limiteAtividade = LocalDateTime.now().minusDays(DIAS_PARA_INATIVAR);
        LocalDateTime hoje = LocalDate.now().atStartOfDay();
        LocalDateTime inicioSemana = LocalDate.now().minusDays(6).atStartOfDay();

        List<Usuario> todosUsuarios = usuarioRepository.findAll();

        long total = todosUsuarios.stream().filter(AdminService::ehUsuarioComum).count();
        long ativos = todosUsuarios.stream()
            .filter(u -> ehUsuarioComum(u) && estaAtivo(u, limiteAtividade))
            .count();
        long inativos = total - ativos;
        long emoceoesHoje = registroRepository.countRegistrosDesde(hoje);

        double taxaAtividade = total > 0 ? (ativos * 100.0 / total) : 0;

        Map<String, Object> stats = new HashMap<>();
        stats.put("totalUsuarios", total);
        stats.put("usuariosAtivos", ativos);
        stats.put("usuariosInativos", inativos);
        stats.put("emocoesHoje", emoceoesHoje);
        stats.put("taxaAtividade", Math.round(taxaAtividade));
        stats.put("diasParaInativar", DIAS_PARA_INATIVAR);

        // Médias emocionais (emoji equivalente é escolhido no frontend a partir de "emocaoMedia")
        List<Object[]> app = registroRepository.contarPorEmocaoDesde(inicioSemana);
        List<Object[]> iot = reacaoDispositivoRepository.contarPorEmocaoDesde(inicioSemana);
        stats.put("mediaApp", EstatisticaEmocional.resumir(app));
        stats.put("mediaDispositivo", EstatisticaEmocional.resumir(iot));
        stats.put("mediaGeral", EstatisticaEmocional.resumir(app, iot));

        return stats;
    }

    /**
     * Retorna lista de todos os usuários (exceto admin) com dados para exibição.
     */
    public List<Map<String, Object>> listarUsuarios() {
        LocalDateTime limiteAtividade = LocalDateTime.now().minusDays(DIAS_PARA_INATIVAR);

        return usuarioRepository.findAll().stream()
            .filter(AdminService::ehUsuarioComum)
            .map(u -> {
                Map<String, Object> dados = new HashMap<>();
                dados.put("id", u.getId());
                dados.put("username", u.getUsername());
                dados.put("ativo", u.isAtivo());
                dados.put("contaPublica", u.isContaPublica());
                dados.put("ultimoAcesso", u.getUltimoAcesso());
                dados.put("criadoEm", u.getCriadoEm());
                dados.put("totalEmocoes", registroRepository.countByUsuarioId(u.getId()));
                // Ativo = usou o sistema nos últimos DIAS_PARA_INATIVAR dias
                dados.put("statusAtividade", estaAtivo(u, limiteAtividade) ? "Ativo" : "Inativo");
                return dados;
            })
            .toList();
    }

    /**
     * Bane um usuário (ativo = false).
     * Mantém todos os registros no sistema.
     * Exige senha do admin (validada no controller).
     */
    public void banirUsuario(Long usuarioId, String motivo) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        if (usuario.isAdmin() || usuario.isDispositivo()) {
            throw new RuntimeException("Não é possível banir esta conta");
        }

        usuario.setAtivo(false);
        usuario.setMotivoBanimento(motivo);
        usuarioRepository.save(usuario);
    }

    /**
     * Readmite um usuário banido (ativo = true).
     */
    public void readmitirUsuario(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        usuario.setAtivo(true);
        usuario.setMotivoBanimento(null);
        usuarioRepository.save(usuario);
    }

    /**
     * Remove definitivamente um usuário (e, por cascade, seus registros emocionais).
     * Admin e conta do dispositivo não podem ser removidos.
     * A senha do admin é validada no controller.
     */
    public void removerUsuario(Long usuarioId) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        if (usuario.isAdmin() || usuario.isDispositivo()) {
            throw new RuntimeException("Não é possível remover esta conta");
        }

        usuarioRepository.delete(usuario);
    }

    /**
     * Retorna tendência emocional dos últimos 7 dias corridos (hoje + 6 anteriores).
     * Cada item: { dia: 0-6 (0=domingo), emocao: "BOM", qtd: 12 }.
     * Como a janela tem exatamente 7 dias, cada dia da semana aparece uma única vez.
     */
    public List<Map<String, Object>> getTendenciaSemanal() {
        LocalDateTime inicio = LocalDate.now().minusDays(6).atStartOfDay();

        List<Map<String, Object>> resultado = new ArrayList<>();
        for (Object[] linha : registroRepository.tendenciaSemanal(inicio)) {
            Map<String, Object> item = new HashMap<>();
            // EXTRACT(DOW ...) pode vir como numeric/double conforme a versão do Postgres
            item.put("dia", ((Number) linha[0]).intValue());
            item.put("emocao", String.valueOf(linha[1]));
            item.put("qtd", ((Number) linha[2]).longValue());
            resultado.add(item);
        }
        return resultado;
    }

    /**
     * Resumo das reações do tablet (IoT simulado) para a aba "Reações".
     * @param periodo "hoje", "semana" ou "tudo"
     */
    public Map<String, Object> getResumoReacoes(String periodo) {
        return EstatisticaEmocional.resumir(
            reacaoDispositivoRepository.contarPorEmocaoDesde(DispositivoService.inicioDoPeriodo(periodo))
        );
    }

    /**
     * Retorna configurações atuais do sistema.
     */
    public ConfiguracaoSistema getConfiguracoes() {
        return configRepository.findById(1L).orElseGet(() -> {
            ConfiguracaoSistema config = new ConfiguracaoSistema();
            return configRepository.save(config);
        });
    }

    /**
     * Altera configurações do sistema (manutenção, registros habilitados).
     */
    public ConfiguracaoSistema salvarConfiguracoes(boolean registrosHabilitados, boolean modoManutencao) {
        ConfiguracaoSistema config = getConfiguracoes();
        config.setRegistrosHabilitados(registrosHabilitados);
        config.setModoManutencao(modoManutencao);
        return configRepository.save(config);
    }

    /**
     * Verifica se a senha fornecida é do administrador.
     * Usado nas confirmações de ações administrativas sensíveis.
     */
    public boolean validarSenhaAdmin(String senha) {
        return usuarioRepository.findByUsername("admin")
            .map(u -> u.getSenha().equals(senha))
            .orElse(false);
    }
}
