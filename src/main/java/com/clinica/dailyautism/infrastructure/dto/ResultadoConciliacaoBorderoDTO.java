package com.clinica.dailyautism.infrastructure.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResultadoConciliacaoBorderoDTO {

    private int quantidadeGuiasAnalisadas;
    private BigDecimal valorTotalBrutoEnviado;
    private BigDecimal valorRecebido;
    private BigDecimal diferencaBruta;
    private BigDecimal percentualRetencaoUtilizado;
    private BigDecimal toleranciaUtilizada;

    private AnaliseConciliacaoDTO visaoBruta;
    private AnaliseConciliacaoDTO visaoLiquida;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AnaliseConciliacaoDTO {
        private String tipo; // BRUTO ou LIQUIDO
        private String titulo;
        private String resumoDiagnostico;
        private boolean semGlosaApenasImposto;
        private boolean matchExato;
        private BigDecimal totalImpostoEstimadoSobreTodas;
        private BigDecimal totalLiquidoEsperadoSobreTodas;
        private List<CenarioConciliacaoDTO> cenarios;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class CenarioConciliacaoDTO {
        private int indice;
        private boolean exato;
        private BigDecimal somaNotasPagasBruto;
        private BigDecimal somaImpostoRetido;
        private BigDecimal somaNotasPagasLiquido;
        private BigDecimal somaNotasGlosadasBruto;
        private BigDecimal diferencaResidual;
        private List<GuiaResumoConciliacaoDTO> guiasPagas;
        private List<GuiaResumoConciliacaoDTO> guiasGlosadas;
        private List<SugestaoGlosaParcialDTO> sugestoesGlosaParcial;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class GuiaResumoConciliacaoDTO {
        private String idGuiaFaturamento;
        private String numeroLoteGuia;
        private String nomePaciente;
        private BigDecimal valorBruto;
        private BigDecimal valorImpostoEstimado;
        private BigDecimal valorLiquidoEstimado;
        private int quantidadeSessoes;
        private String resumoEspecialidades;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class SugestaoGlosaParcialDTO {
        private String especialidade;
        private BigDecimal valorUnitario;
        private int quantidadeSessoesEstimada;
        private BigDecimal valorTotalEstimado;
        private String descricao;
    }
}
