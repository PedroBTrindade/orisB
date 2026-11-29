package com.oris.config;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * ApiExceptionHandler: padroniza erros de validação (@Valid) no formato { "erro": "mensagem" },
 * o mesmo que os controllers já usam — assim o frontend sempre consegue exibir a mensagem.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> tratarValidacao(MethodArgumentNotValidException e) {
        String mensagem = e.getBindingResult().getFieldErrors().stream()
            .map(erro -> erro.getDefaultMessage())
            .findFirst()
            .orElse("Dados inválidos");
        return ResponseEntity.badRequest().body(Map.of("erro", mensagem));
    }
}
