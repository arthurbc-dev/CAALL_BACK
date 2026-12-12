package caal.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class MensagemDTO {
     @NotBlank(message = "A mensagem é obrigatoria")
     @Size(max = 500, message = "A mensagem deve ficar no maximo com 500 caracters")
     private String mensagem;
}
