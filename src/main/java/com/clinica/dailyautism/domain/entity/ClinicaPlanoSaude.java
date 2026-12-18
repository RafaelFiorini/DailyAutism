package com.clinica.dailyautism.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;

import java.math.BigDecimal;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = false)
@SQLRestriction("ativo = true")
public class ClinicaPlanoSaude extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, length = 36)
    private String idClinicaPlanoSaude;

    @ManyToOne
    @JoinColumn(name = "idClinica", nullable = false)
    private Clinica clinica;

    @ManyToOne
    @JoinColumn(name = "idPlanoSaude", nullable = false)
    private PlanoSaude planoSaude;

    /** Dia do mês sugerido para envio do lote/guia ao convênio. */
    private Integer diaCorteEnvio;

    /** Prazo em dias após o envio para previsão de pagamento pelo convênio. */
    @Builder.Default
    private Integer prazoPagamentoDias = 30;

    /** Percentual padrão de retenção de impostos na fonte por este convênio (ex: 6.15 para IRRF+CSRF). */
    @Column(precision = 5, scale = 2)
    private BigDecimal percentualRetencaoPadrao;
}