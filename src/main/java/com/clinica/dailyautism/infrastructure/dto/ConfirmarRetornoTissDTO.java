package com.clinica.dailyautism.infrastructure.dto;

import com.clinica.dailyautism.domain.entity.StatusGuiaFaturamento;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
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
public class ConfirmarRetornoTissDTO {

    private LocalDate dataPagamento;

    @NotEmpty(message = "Informe ao menos uma guia casada para aplicar o retorno TISS.")
    @Valid
    private List<ItemConfirmacaoTissDTO> itens;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ItemConfirmacaoTissDTO {
        @NotNull
        private String idGuiaFaturamento;
        @NotNull
        private StatusGuiaFaturamento status;
        private BigDecimal valorPago;
        private BigDecimal valorGlosado;
        private String codigoGlosaAns;
        private String motivoGlosa;
    }
}
