package com.oris.controller;

import com.oris.entity.Usuario;
import com.oris.repository.UsuarioRepository;
import com.oris.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * UsuarioController: endpoints REST para operações do próprio usuário.
 *
 * Base URL: /api/usuarios
 *
 * Rotas:
 *  PUT  /api/usuarios/{id}/privacidade — altera visibilidade da conta
 *  POST /api/usuarios/{id}/acesso      — registra uso do app e confirma se a conta segue válida
 *  POST /api/usuarios/{id}/excluir     — exclui a própria conta (exige senha)
 */
@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioRepository usuarioRepository;
    private final AuthService authService;

    /**
     * PUT /api/usuarios/{id}/privacidade
     * Altera se a conta do usuário é pública ou privada.
     * Body: { "contaPublica": true/false }
     */
    @PutMapping("/{id}/privacidade")
    public ResponseEntity<?> alterarPrivacidade(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body) {
        try {
            Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

            boolean contaPublica = body.getOrDefault("contaPublica", false);
            usuario.setContaPublica(contaPublica);
            usuarioRepository.save(usuario);

            return ResponseEntity.ok(Map.of(
                "mensagem", "Privacidade atualizada com sucesso",
                "contaPublica", contaPublica
            ));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(Map.of("erro", e.getMessage()));
        }
    }

    /**
     * POST /api/usuarios/{id}/acesso
     * Chamado quando o app abre com sessão salva. Renova o "último acesso" (usuário volta a
     * ser considerado ativo) e informa se a conta foi banida/removida: { "ativo": true/false }.
     */
    @PostMapping("/{id}/acesso")
    public ResponseEntity<?> registrarAcesso(@PathVariable Long id) {
        return ResponseEntity.ok(Map.of("ativo", authService.registrarAcesso(id)));
    }

    /**
     * POST /api/usuarios/{id}/excluir
     * Exclusão da própria conta. Body: { "senha": "..." }
     * 401 se a senha estiver incorreta.
     */
    @PostMapping("/{id}/excluir")
    public ResponseEntity<?> excluirConta(
            @PathVariable Long id,
            @RequestBody Map<String, String> body) {
        try {
            String senha = body.getOrDefault("senha", "");
            if (!authService.excluirConta(id, senha)) {
                return ResponseEntity.status(401).body(Map.of("erro", "Senha incorreta"));
            }
            return ResponseEntity.ok(Map.of("mensagem", "Conta excluída com sucesso"));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(Map.of("erro", e.getMessage()));
        }
    }
}
