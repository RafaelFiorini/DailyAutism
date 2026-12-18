package com.clinica.dailyautism.infrastructure.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConfirmarConciliacaoBorderoDTO {

    @NotEmpty(message = "Informe ao menos uma guia paga para confirmar a conciliação.")
    private List<String> idsGuiasPagas;

    private List<String> idsGuiasGlosadas;

    private boolean aplicarRetencaoImposto;
    private BigDecimal percentualRetencao;
    private LocalDate dataPagamento;
    private String motivoGlosaPadrao;
}
