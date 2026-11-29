package com.oris.service;

import com.oris.dto.AuthDTOs.*;
import com.oris.entity.Usuario;
import com.oris.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * AuthService: contém toda a lógica de negócio de autenticação do ORIS.
 *
 * Responsabilidades:
 *  - Validar credenciais de login
 *  - Cadastrar novos usuários com validações
 *  - Impedir criação/acesso do admin via fluxo normal
 *  - Registrar último acesso do usuário
 */
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;

    /**
     * Realiza o login do usuário.
     *
     * Fluxo:
     *  1. Busca usuário pelo username
     *  2. Verifica se existe
     *  3. Verifica se está ativo (não banido)
     *  4. Valida a senha
     *  5. Registra o último acesso
     *  6. Retorna dados do usuário
     *
     * @throws RuntimeException com mensagem específica para cada falha
     */
    public LoginResponse login(LoginRequest request) {
        // Busca usuário — username sem @ no banco
        String usernameClean = request.getUsername().replace("@", "");

        Optional<Usuario> optUsuario = usuarioRepository.findByUsername(usernameClean);

        // Usuário não encontrado — mensagem genérica para evitar enumeração
        if (optUsuario.isEmpty()) {
            throw new RuntimeException("senha ou nome de usuário são incompatíveis");
        }

        Usuario usuario = optUsuario.get();

        // Conta banida — mensagem específica conforme especificação
        if (!usuario.isAtivo()) {
            throw new RuntimeException("Esta conta foi desativada");
        }

        // Senha incorreta
        if (!usuario.getSenha().equals(request.getSenha())) {
            throw new RuntimeException("senha ou nome de usuário são incompatíveis");
        }

        // Registra o momento do login para calcular atividade
        usuario.setUltimoAcesso(LocalDateTime.now());
        usuarioRepository.save(usuario);

        return new LoginResponse(
            usuario.getId(),
            usuario.getUsername(),
            usuario.isAdmin(),
            usuario.isContaPublica(),
            usuario.isAtivo(),
            usuario.isDispositivo()
        );
    }

    /**
     * Cadastra um novo usuário.
     *
     * Validações:
     *  - Username não pode ser "admin"
     *  - Username não pode já existir
     *  - Senha e confirmação devem ser iguais
     *  - Senha validada pelo @Pattern no DTO
     */
    public LoginResponse cadastrar(CadastroRequest request) {
        // Remove "@" digitado no início (o login também remove, então os dois ficam consistentes)
        String username = request.getUsername().replace("@", "").trim();

        if (username.length() < 3) {
            throw new RuntimeException("Username deve ter entre 3 e 50 caracteres");
        }

        // Impede criação de contas reservadas (admin e dispositivo IoT), ignorando maiúsculas
        if (username.equalsIgnoreCase("admin") || username.equalsIgnoreCase("reacoes")) {
            throw new RuntimeException("Nome de usuário já foi registrado");
        }

        // Verifica duplicidade de username
        if (usuarioRepository.existsByUsername(username)) {
            throw new RuntimeException("Nome de usuário já foi registrado");
        }

        // Valida se senha e confirmação coincidem
        if (!request.getSenha().equals(request.getConfirmacaoSenha())) {
            throw new RuntimeException("A senha e a confirmação de senha devem ser iguais");
        }

        // Cria novo usuário
        Usuario usuario = new Usuario();
        usuario.setUsername(username);
        usuario.setSenha(request.getSenha());
        usuario.setAdmin(false);
        usuario.setAtivo(true);
        usuario.setContaPublica(false); // padrão: privado
        usuario.setCriadoEm(LocalDateTime.now());
        // Criar a conta já conta como uso: o usuário nasce "ativo"
        usuario.setUltimoAcesso(LocalDateTime.now());

        usuarioRepository.save(usuario);

        return new LoginResponse(
            usuario.getId(),
            usuario.getUsername(),
            false,
            false,
            true,
            false
        );
    }

    /**
     * Valida a senha de um usuário — usado no logout com confirmação
     * e em ações administrativas sensíveis.
     */
    public boolean validarSenha(Long usuarioId, String senha) {
        return usuarioRepository.findById(usuarioId)
            .map(u -> u.getSenha().equals(senha))
            .orElse(false);
    }

    /**
     * Registra um acesso (usado quando o app é aberto com a sessão já salva no navegador).
     * Qualquer uso renova o "último acesso" e, portanto, volta a contar como usuário ativo.
     *
     * @return true se a conta continua válida (existe e não foi banida);
     *         false se foi banida/removida — o frontend então encerra a sessão.
     */
    public boolean registrarAcesso(Long usuarioId) {
        return usuarioRepository.findById(usuarioId)
            .map(u -> {
                if (!u.isAtivo()) {
                    return false;
                }
                u.setUltimoAcesso(LocalDateTime.now());
                usuarioRepository.save(u);
                return true;
            })
            .orElse(false);
    }

    /**
     * Exclusão da própria conta pelo usuário (exige a senha).
     * Os registros emocionais do usuário são apagados junto (cascade na entidade).
     * Admin e conta do dispositivo não podem ser apagados.
     *
     * @return false se a senha estiver incorreta
     */
    public boolean excluirConta(Long usuarioId, String senha) {
        Usuario usuario = usuarioRepository.findById(usuarioId)
            .orElseThrow(() -> new RuntimeException("Usuário não encontrado"));

        if (usuario.isAdmin() || usuario.isDispositivo()) {
            throw new RuntimeException("Esta conta não pode ser excluída");
        }
        if (!usuario.getSenha().equals(senha)) {
            return false;
        }

        usuarioRepository.delete(usuario);
        return true;
    }
}
