package com.clinica.dailyautism.infrastructure.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
public class SimularConciliacaoBorderoDTO {

    private String idClinica;
    private String idPlanoSaude;
    private String protocoloLoteEnvio;
    private LocalDate dataEnvioConvenio;
    private List<String> idsGuias;

    @NotNull(message = "Informe o valor total recebido/depositado pelo convênio.")
    @Positive(message = "O valor recebido deve ser maior que zero.")
    private BigDecimal valorRecebido;

    /** Percentual de retenção de impostos para a Visão B (Líquido). Se nulo, usa o padrão do convênio ou 6.15%. */
    private BigDecimal percentualRetencao;

    /** Tolerância em reais para arredondamentos (padrão R$ 0,05). */
    private BigDecimal tolerancia;
}
