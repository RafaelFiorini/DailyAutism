package com.clinica.dailyautism.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class RegistrarPagamentoGuiaDTO {
    private LocalDate dataPagamento;
    private BigDecimal valorPago;
    private BigDecimal valorImpostoRetido;
}
