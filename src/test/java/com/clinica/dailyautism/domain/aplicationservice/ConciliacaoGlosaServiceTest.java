package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.ClinicaPlanoSaudeRepository;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import com.clinica.dailyautism.infrastructure.dto.ConfirmarConciliacaoBorderoDTO;
import com.clinica.dailyautism.infrastructure.dto.GuiaFaturamentoDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoConciliacaoBorderoDTO;
import com.clinica.dailyautism.infrastructure.dto.SimularConciliacaoBorderoDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ConciliacaoGlosaServiceTest {

    @Mock private GuiaFaturamentoConvenioRepository guiaRepository;
    @Mock private ClinicaPlanoSaudeRepository clinicaPlanoSaudeRepository;
    @Mock private FaturamentoConvenioService faturamentoConvenioService;
    @Mock private ClinicaAccessHelper clinicaAccessHelper;

    @InjectMocks
    private ConciliacaoGlosaService service;

    private GuiaFaturamentoConvenio criarGuia(String id, String lote, String nomePac, String valor, List<GuiaFaturamentoItem> itens) {
        Clinica clinica = Clinica.builder().idClinica("c-1").build();
        PlanoSaude plano = PlanoSaude.builder().idPlanoSaude("pl-1").nomePlano("UNIMED").build();
        Pessoa pessoa = Pessoa.builder().nomePessoa(nomePac).build();
        Paciente paciente = Paciente.builder().idPaciente("pac-" + id).pessoaPaciente(pessoa).build();

        return GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento(id)
                .clinica(clinica)
                .planoSaude(plano)
                .paciente(paciente)
                .numeroLoteGuia(lote)
                .valorTotal(new BigDecimal(valor))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO)
                .itens(itens)
                .build();
    }

    @Test
    void simularConciliacao_identificaNotasGlosadasNaVisaoBruta() {
        GuiaFaturamentoConvenio g1 = criarGuia("g1", "FAT-1", "Julia", "4000.00", List.of());
        GuiaFaturamentoConvenio g2 = criarGuia("g2", "FAT-2", "Pedro", "3600.00", List.of());
        GuiaFaturamentoConvenio g3 = criarGuia("g3", "FAT-3", "Lucas", "1000.00", List.of());
        GuiaFaturamentoConvenio g4 = criarGuia("g4", "FAT-4", "Maria", "1400.00", List.of());

        when(guiaRepository.findById("g1")).thenReturn(Optional.of(g1));
        when(guiaRepository.findById("g2")).thenReturn(Optional.of(g2));
        when(guiaRepository.findById("g3")).thenReturn(Optional.of(g3));
        when(guiaRepository.findById("g4")).thenReturn(Optional.of(g4));
        when(clinicaAccessHelper.validarEAcessarClinica(any(), any())).thenReturn(g1.getClinica());

        SimularConciliacaoBorderoDTO dto = SimularConciliacaoBorderoDTO.builder()
                .idsGuias(List.of("g1", "g2", "g3", "g4"))
                .valorRecebido(new BigDecimal("8600.00"))
                .percentualRetencao(new BigDecimal("6.15"))
                .build();

        ResultadoConciliacaoBorderoDTO res = service.simularConciliacao(dto, "sec@clinica.com");

        assertEquals(new BigDecimal("10000.00"), res.getValorTotalBrutoEnviado());
        assertEquals(new BigDecimal("1400.00"), res.getDiferencaBruta());
        assertTrue(res.getVisaoBruta().isMatchExato());
        assertEquals(1, res.getVisaoBruta().getCenarios().size());
        assertEquals(3, res.getVisaoBruta().getCenarios().get(0).getGuiasPagas().size());
        assertEquals(1, res.getVisaoBruta().getCenarios().get(0).getGuiasGlosadas().size());
        assertEquals("Maria", res.getVisaoBruta().getCenarios().get(0).getGuiasGlosadas().get(0).getNomePaciente());
    }

    @Test
    void simularConciliacao_detectaDiferenca100PorCentoImpostoRetidoNaVisaoLiquida() {
        GuiaFaturamentoConvenio g1 = criarGuia("g1", "FAT-1", "Julia", "6000.00", List.of());
        GuiaFaturamentoConvenio g2 = criarGuia("g2", "FAT-2", "Pedro", "4000.00", List.of());

        when(guiaRepository.findById("g1")).thenReturn(Optional.of(g1));
        when(guiaRepository.findById("g2")).thenReturn(Optional.of(g2));
        when(clinicaAccessHelper.validarEAcessarClinica(any(), any())).thenReturn(g1.getClinica());

        // 10.000,00 - 6,15% (615,00) = 9.385,00
        SimularConciliacaoBorderoDTO dto = SimularConciliacaoBorderoDTO.builder()
                .idsGuias(List.of("g1", "g2"))
                .valorRecebido(new BigDecimal("9385.00"))
                .percentualRetencao(new BigDecimal("6.15"))
                .build();

        ResultadoConciliacaoBorderoDTO res = service.simularConciliacao(dto, "sec@clinica.com");

        assertFalse(res.getVisaoBruta().isMatchExato());
        assertTrue(res.getVisaoLiquida().isMatchExato());
        assertTrue(res.getVisaoLiquida().isSemGlosaApenasImposto());
        assertEquals(2, res.getVisaoLiquida().getCenarios().get(0).getGuiasPagas().size());
        assertEquals(0, res.getVisaoLiquida().getCenarios().get(0).getGuiasGlosadas().size());
        assertEquals(new BigDecimal("615.00"), res.getVisaoLiquida().getCenarios().get(0).getSomaImpostoRetido());
    }

    @Test
    void simularConciliacao_sugereGlosaParcialPorEspecialidadeQuandoNaoFechaExato() {
        GuiaFaturamentoItem sessaoPsico = GuiaFaturamentoItem.builder()
                .idGuiaItem("i1")
                .tipoCompromissoNome("Psicologia")
                .valorUnitarioConvenio(new BigDecimal("150.00"))
                .dataHoraAtendimento(LocalDateTime.now())
                .build();
        GuiaFaturamentoConvenio g1 = criarGuia("g1", "FAT-1", "Julia", "1500.00", List.of(sessaoPsico));
        GuiaFaturamentoConvenio g2 = criarGuia("g2", "FAT-2", "Pedro", "1000.00", List.of(sessaoPsico));

        when(guiaRepository.findById("g1")).thenReturn(Optional.of(g1));
        when(guiaRepository.findById("g2")).thenReturn(Optional.of(g2));
        when(clinicaAccessHelper.validarEAcessarClinica(any(), any())).thenReturn(g1.getClinica());

        // Plano pagou R$ 2.350,00 (glosou 1 sessão de Psicologia de R$ 150,00)
        SimularConciliacaoBorderoDTO dto = SimularConciliacaoBorderoDTO.builder()
                .idsGuias(List.of("g1", "g2"))
                .valorRecebido(new BigDecimal("2350.00"))
                .percentualRetencao(new BigDecimal("6.15"))
                .build();

        ResultadoConciliacaoBorderoDTO res = service.simularConciliacao(dto, "sec@clinica.com");

        assertFalse(res.getVisaoBruta().isMatchExato());
        assertFalse(res.getVisaoBruta().getCenarios().isEmpty());
        var sugestoes = res.getVisaoBruta().getCenarios().get(0).getSugestoesGlosaParcial();
        assertFalse(sugestoes.isEmpty());
        assertEquals("Psicologia", sugestoes.get(0).getEspecialidade());
        assertEquals(1, sugestoes.get(0).getQuantidadeSessoesEstimada());
    }

    @Test
    void confirmarConciliacao_gravaPagasComImpostoEGlosadasEmLote() {
        GuiaFaturamentoConvenio g1 = criarGuia("g1", "FAT-1", "Julia", "1000.00", List.of());
        GuiaFaturamentoConvenio g2 = criarGuia("g2", "FAT-2", "Maria", "500.00", List.of());

        when(guiaRepository.findById("g1")).thenReturn(Optional.of(g1));
        when(guiaRepository.findById("g2")).thenReturn(Optional.of(g2));
        when(clinicaAccessHelper.validarEAcessarClinica(any(), any())).thenReturn(g1.getClinica());

        ConfirmarConciliacaoBorderoDTO dto = ConfirmarConciliacaoBorderoDTO.builder()
                .idsGuiasPagas(List.of("g1"))
                .idsGuiasGlosadas(List.of("g2"))
                .aplicarRetencaoImposto(true)
                .percentualRetencao(new BigDecimal("6.15"))
                .dataPagamento(LocalDate.of(2026, 12, 17))
                .build();

        List<GuiaFaturamentoDTO> res = service.confirmarConciliacao(dto, "sec@clinica.com");

        assertEquals(2, res.size());
        assertEquals(StatusGuiaFaturamento.PAGA, g1.getStatus());
        assertEquals(new BigDecimal("61.50"), g1.getValorImpostoRetido());
        assertEquals(new BigDecimal("938.50"), g1.getValorPago());
        assertEquals(StatusGuiaFaturamento.GLOSADA, g2.getStatus());
        assertEquals(new BigDecimal("500.00"), g2.getValorGlosado());
        verify(guiaRepository).saveAll(any());
    }
}
