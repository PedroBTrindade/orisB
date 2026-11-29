package com.oris.controller;

import com.oris.dto.RegistroDTOs.ReacaoDispositivoRequest;
import com.oris.service.DispositivoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * DispositivoController: endpoint usado pelo tablet (IoT simulado).
 *
 * Base URL: /api/dispositivo
 *
 * Rotas:
 *  POST /api/dispositivo/reacoes — registra uma reação anônima { "emocao": "BOM" }
 */
@RestController
@RequestMapping("/api/dispositivo")
@RequiredArgsConstructor
public class DispositivoController {

    private final DispositivoService dispositivoService;

    @PostMapping("/reacoes")
    public ResponseEntity<?> registrarReacao(@Valid @RequestBody ReacaoDispositivoRequest request) {
        try {
            dispositivoService.registrarReacao(request.getEmocao());
            return ResponseEntity.status(201).body(Map.of("mensagem", "Reação registrada"));
        } catch (RuntimeException e) {
            return ResponseEntity.status(400).body(Map.of("erro", e.getMessage()));
        }
    }
}
