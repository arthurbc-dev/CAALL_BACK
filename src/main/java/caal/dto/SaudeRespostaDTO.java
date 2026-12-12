package caal.dto;


import caal.enums.TipoSanguineo;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaudeRespostaDTO {
    private String nome;
    private TipoSanguineo tipoSanguineo;
    private String condicaoSaude;
    private String alergias;
    private String medicamentos;
}

