package caal.service;

import caal.config.FirebaseConfig;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.Notification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@Service
public class FcmService {
    private final FirebaseConfig firebaseConfig;

    public FcmService(FirebaseConfig firebaseConfig){
        this.firebaseConfig = firebaseConfig;
    }

    public String enviar (String token, String titulo, String corpo, Map<String, String> dados){
        if(!firebaseConfig.isDisponivel()){
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Firebase nao configurado");
        }

        try {
            Message mensagem = Message.builder().setToken(token).setNotification(Notification.builder().setTitle(titulo).setBody(corpo).build()).putAllData(dados).build();

            return FirebaseMessaging.getInstance().send(mensagem);
       }catch(FirebaseMessagingException e){
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Falha ao enviar notificacao " + e.getMessagingErrorCode());
        }

    }
}
