package caal.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
public class FirebaseConfig {

    private static final Logger log = LoggerFactory.getLogger(FirebaseConfig.class);

    private final boolean disponivel;

    public FirebaseConfig(@Value("${firebase.credentials:}") String caminho) {
        this.disponivel = inicializar(caminho);
    }

    private boolean inicializar(String caminho){
        if (caminho == null || caminho.isBlank()){
            log.warn("FIREBASE_CREDENTIALS ausente: notificacoes push desabilitadas");
            return false;
        }
        try(InputStream credencial = Files.newInputStream(Path.of(caminho))){
            if (FirebaseApp.getApps().isEmpty()){
                FirebaseApp.initializeApp(FirebaseOptions.builder().setCredentials(GoogleCredentials.fromStream(credencial)).build());
            }
            return true;
        }catch (Exception e){
            log.error("Falha ao inicializar o Firebase {}", e.getMessage());
            return false;
        }

    }
    public boolean isDisponivel() {
        return disponivel;
    }
}
