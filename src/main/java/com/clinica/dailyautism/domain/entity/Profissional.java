package com.clinica.dailyautism.domain.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.SQLRestriction;
import java.math.BigDecimal;
import java.util.List;

@Entity
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(of = "idProf", callSuper = false)
@ToString(exclude = {"pessoaProf", "pacientes"})
@SQLRestriction("ativo = true")
public class Profissional extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(nullable = false, length = 36)
    private String idProf;

    @OneToOne(cascade = CascadeType.ALL)
    @JoinColumn(name = "pessoaProf", referencedColumnName = "idPessoa")
    private Pessoa pessoaProf;

    private String conselhoProf;

    /** Código Brasileiro de Ocupações (CBO) para faturamento TISS (ex: 251510 Psicólogo, 223810 Fono). */
    @Column(length = 20)
    private String cbo;

    @Column(precision = 12, scale = 2)
    private BigDecimal valorSessaoParticular;

    @OneToMany(mappedBy = "profissional")
    private List<ProfissionalPaciente> pacientes;
}