// SaveClinicaPlanoSaudeDTO
package com.clinica.dailyautism.infrastructure.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SaveClinicaPlanoSaudeDTO {
    private String idClinica;
    private String idPlanoSaude;
    private Integer diaCorteEnvio;
    private Integer prazoPagamentoDias;
    private BigDecimal percentualRetencaoPadrao;
}