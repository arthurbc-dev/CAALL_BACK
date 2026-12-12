package caal.controller;

import caal.dto.MensagemDTO;
import caal.service.MensagemService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/mensagens")
public class MensagemController {
    private final MensagemService mensagemService;

    public MensagemController(MensagemService mensagemService){
        this.mensagemService = mensagemService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String >> enviar(Authentication autenticacao,
                                                       @Valid @RequestBody MensagemDTO dto ){

        String mensagemId = mensagemService.enviar(autenticacao.getName(), dto);

        return ResponseEntity.status(HttpStatus.ACCEPTED).body(Map.of("mensagemId" , mensagemId));

    }

}
