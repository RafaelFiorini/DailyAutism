package com.clinica.dailyautism.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Resumo agrupado de um borderô (lote) de guias enviadas a um convênio em uma data/protocolo.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BorderoEnvioDTO {

    private String chaveBordero;
    private String protocoloLoteEnvio;
    private String idClinica;
    private String idPlanoSaude;
    private String nomePlanoSaude;
    private LocalDate dataEnvioConvenio;
    private LocalDate dataPrevisaoPagamento;
    private BigDecimal percentualRetencaoPadrao;
    private int quantidadeGuias;
    private int quantidadePendentes;
    private int quantidadePagas;
    private int quantidadeGlosadas;
    private BigDecimal valorTotalEnviado;
    private BigDecimal valorTotalPago;
    private BigDecimal valorTotalImpostoRetido;
    private BigDecimal valorTotalGlosado;
    private List<GuiaFaturamentoDTO> guias;
}
