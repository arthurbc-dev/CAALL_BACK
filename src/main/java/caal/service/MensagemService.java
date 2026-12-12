package caal.service;

import caal.dto.MensagemDTO;
import caal.entity.Responsavel;
import caal.entity.Usuario;
import caal.repository.ResponsavelRepository;
import caal.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
public class MensagemService {

    private final UsuarioRepository usuarioRepository;
    private final ResponsavelRepository responsavelRepository;
    private final FcmService fcmService;

    public MensagemService(UsuarioRepository usuarioRepository,ResponsavelRepository responsavelRepository, FcmService fcmService){
        this.usuarioRepository = usuarioRepository;
        this.responsavelRepository = responsavelRepository;
        this.fcmService = fcmService;

    }

    public String enviar(String usuarioLogado, MensagemDTO dto){
        Usuario assistido = usuarioRepository.findByUsuario(usuarioLogado).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));

        Responsavel responsavel = responsavelRepository.findByUsuarioId(assistido.getId()).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Nenhum responsavel vinculado"));

        String token = responsavel.getFcmToken();
        if(token == null || token.isBlank()){
            throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Responsavel sem token de notificacao");
        }

        return fcmService.enviar(token, "Mensagem de" + assistido.getUsuario(), dto.getMensagem(), Map.of("assistidoId", assistido.getId().toString(), "tipo", "mensagem de" ));
    }



}
