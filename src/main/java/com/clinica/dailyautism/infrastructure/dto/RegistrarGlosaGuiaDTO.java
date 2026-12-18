package com.clinica.dailyautism.infrastructure.dto;

import com.clinica.dailyautism.domain.entity.StatusGuiaFaturamento;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RegistrarGlosaGuiaDTO {

    @NotNull(message = "Informe o status de glosa/recurso (GLOSADA, PAGA_PARCIALMENTE ou EM_RECURSO_GLOSA)")
    private StatusGuiaFaturamento status;

    private BigDecimal valorPago;
    private BigDecimal valorImpostoRetido;
    private BigDecimal valorGlosado;
    private String motivoGlosa;
    private String codigoGlosaAns;
    private LocalDate dataRecursoGlosa;
    private LocalDate dataPagamento;
}
