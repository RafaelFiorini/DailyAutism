package com.clinica.dailyautism.infrastructure.dto;

import jakarta.validation.constraints.NotEmpty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportarBorderoDTO {

    @NotEmpty(message = "Informe ao menos uma guia para exportar o borderô.")
    private List<String> idsGuias;

    private String numeroLote;
}
