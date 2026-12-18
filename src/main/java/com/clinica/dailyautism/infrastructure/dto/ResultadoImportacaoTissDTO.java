package com.clinica.dailyautism.infrastructure.dto;

import com.clinica.dailyautism.domain.entity.StatusGuiaFaturamento;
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
public class ResultadoImportacaoTissDTO {

    private String nomeArquivo;
    private String versaoTiss;
    private String registroAnsOperadora;
    private String nomeOperadora;
    private String numeroLote;
    private String numeroProtocolo;
    private LocalDate dataPagamento;

    private BigDecimal valorTotalInformado;
    private BigDecimal valorTotalProcessado;
    private BigDecimal valorTotalLiberado;
    private BigDecimal valorTotalGlosado;

    private int quantidadeGuiasXml;
    private int quantidadeCasadas;
    private int quantidadeNaoEncontradas;

    private List<ItemRetornoTissDTO> itens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemRetornoTissDTO {
        private String numeroGuiaPrestador;
        private String numeroGuiaOperadora;
        private String numeroCarteirinha;
        private String nomeBeneficiario;
        private BigDecimal valorInformado;
        private BigDecimal valorLiberado;
        private BigDecimal valorGlosa;
        private String codigoGlosaAns;
        private String descricaoGlosaAns;
        private StatusGuiaFaturamento statusSugerido;

        private boolean casada;
        private String criterioMatch;
        private String idGuiaFaturamento;
        private String numeroLoteGuiaSistema;
        private String nomePacienteSistema;
        private BigDecimal valorTotalSistema;
    }
}
