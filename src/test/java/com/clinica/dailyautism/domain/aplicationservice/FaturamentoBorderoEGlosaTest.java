package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.*;
import com.clinica.dailyautism.infrastructure.dto.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class FaturamentoBorderoEGlosaTest {

    @Mock private GuiaFaturamentoConvenioRepository guiaRepository;
    @Mock private GuiaFaturamentoItemRepository guiaItemRepository;
    @Mock private CompromissoRepository compromissoRepository;
    @Mock private PacienteRepository pacienteRepository;
    @Mock private PlanoSaudeRepository planoSaudeRepository;
    @Mock private ResponsavelRepository responsavelRepository;
    @Mock private PacientePlanoSaudeRepository pacientePlanoSaudeRepository;
    @Mock private ClinicaPlanoSaudeRepository clinicaPlanoSaudeRepository;
    @Mock private TabelaPrecoService tabelaPrecoService;
    @Mock private ClinicaAccessHelper clinicaAccessHelper;
    @Mock private GuiaPdfService guiaPdfService;
    @Mock private AssinaturaEletronicaProvider assinaturaProvider;

    @InjectMocks
    private FaturamentoConvenioService service;

    @Test
    void enviarLoteAoConvenio_geraProtocoloBorderoParaTodasGuias() {
        Clinica clinica = Clinica.builder().idClinica("c-1").nomeClinica("Clinica A").build();
        PlanoSaude plano = PlanoSaude.builder().idPlanoSaude("pl-1").nomePlano("UNIMED").build();

        GuiaFaturamentoConvenio g1 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-1").clinica(clinica).planoSaude(plano)
                .valorTotal(new BigDecimal("1200.00")).status(StatusGuiaFaturamento.ASSINADA).build();
        GuiaFaturamentoConvenio g2 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-2").clinica(clinica).planoSaude(plano)
                .valorTotal(new BigDecimal("800.00")).status(StatusGuiaFaturamento.ASSINADA).build();

        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(clinica);
        when(planoSaudeRepository.findById("pl-1")).thenReturn(Optional.of(plano));
        when(guiaRepository.findByClinicaIdClinicaAndPlanoSaudeIdPlanoSaudeAndStatus("c-1", "pl-1", StatusGuiaFaturamento.ASSINADA))
                .thenReturn(List.of(g1, g2));
        when(clinicaPlanoSaudeRepository.findByClinicaIdClinicaAndPlanoSaudeIdPlanoSaude("c-1", "pl-1"))
                .thenReturn(Optional.of(ClinicaPlanoSaude.builder().prazoPagamentoDias(30).build()));

        EnviarLoteGuiasDTO dto = new EnviarLoteGuiasDTO();
        dto.setIdClinica("c-1");
        dto.setIdPlanoSaude("pl-1");
        dto.setDataEnvio(LocalDate.of(2026, 12, 5));

        ResultadoLoteGuiasDTO res = service.enviarLoteAoConvenio(dto, "sec@clinica.com");

        assertNotNull(res.getProtocoloLoteEnvio());
        assertTrue(res.getProtocoloLoteEnvio().startsWith("BORD-20261205-"));
        assertEquals(res.getProtocoloLoteEnvio(), g1.getProtocoloLoteEnvio());
        assertEquals(res.getProtocoloLoteEnvio(), g2.getProtocoloLoteEnvio());
        assertEquals(new BigDecimal("2000.00"), res.getValorTotal());
    }

    @Test
    void registrarGlosaOuRecurso_calculaGlosaEGravaMotivoECodigoAns() {
        Clinica clinica = Clinica.builder().idClinica("c-1").build();
        GuiaFaturamentoConvenio guia = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-1").clinica(clinica)
                .valorTotal(new BigDecimal("1000.00"))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO)
                .build();

        when(guiaRepository.findById("g-1")).thenReturn(Optional.of(guia));
        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(clinica);
        when(guiaRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        RegistrarGlosaGuiaDTO dto = RegistrarGlosaGuiaDTO.builder()
                .status(StatusGuiaFaturamento.PAGA_PARCIALMENTE)
                .valorPago(new BigDecimal("800.00"))
                .valorImpostoRetido(new BigDecimal("50.00"))
                .codigoGlosaAns("1702")
                .motivoGlosa("1 sessao sem assinatura")
                .build();

        GuiaFaturamentoConvenio salva = service.registrarGlosaOuRecurso("g-1", dto, "sec@clinica.com");

        assertEquals(StatusGuiaFaturamento.PAGA_PARCIALMENTE, salva.getStatus());
        assertEquals(new BigDecimal("150.00"), salva.getValorGlosado());
        assertEquals("1702", salva.getCodigoGlosaAns());
        assertEquals("1 sessao sem assinatura", salva.getMotivoGlosa());
    }

    @Test
    void listarBorderos_agrupaPorProtocoloESomaTotais() {
        Clinica clinica = Clinica.builder().idClinica("c-1").nomeClinica("Clinica A").build();
        PlanoSaude plano = PlanoSaude.builder().idPlanoSaude("pl-1").nomePlano("UNIMED").build();

        GuiaFaturamentoConvenio g1 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-1").clinica(clinica).planoSaude(plano)
                .numeroLoteGuia("FAT-202611-0001")
                .protocoloLoteEnvio("BORD-20261205-AAA111")
                .dataEnvioConvenio(LocalDate.of(2026, 12, 5))
                .valorTotal(new BigDecimal("600.00"))
                .valorPago(new BigDecimal("563.10"))
                .valorImpostoRetido(new BigDecimal("36.90"))
                .status(StatusGuiaFaturamento.PAGA)
                .build();

        GuiaFaturamentoConvenio g2 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-2").clinica(clinica).planoSaude(plano)
                .numeroLoteGuia("FAT-202611-0002")
                .protocoloLoteEnvio("BORD-20261205-AAA111")
                .dataEnvioConvenio(LocalDate.of(2026, 12, 5))
                .valorTotal(new BigDecimal("400.00"))
                .valorGlosado(new BigDecimal("400.00"))
                .status(StatusGuiaFaturamento.GLOSADA)
                .build();

        when(clinicaAccessHelper.loadUserOrNull("sec@clinica.com")).thenReturn(null);
        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(clinica);
        when(guiaRepository.findByClinicaIdClinicaOrderByCompetenciaFimDesc("c-1")).thenReturn(List.of(g1, g2));
        when(clinicaPlanoSaudeRepository.findByClinicaIdClinicaAndPlanoSaudeIdPlanoSaude("c-1", "pl-1"))
                .thenReturn(Optional.of(ClinicaPlanoSaude.builder()
                        .percentualRetencaoPadrao(new BigDecimal("6.15"))
                        .build()));

        List<BorderoEnvioDTO> borderos = service.listarBorderos("c-1", null, "sec@clinica.com");

        assertEquals(1, borderos.size());
        BorderoEnvioDTO b = borderos.get(0);
        assertEquals("BORD-20261205-AAA111", b.getProtocoloLoteEnvio());
        assertEquals(2, b.getQuantidadeGuias());
        assertEquals(1, b.getQuantidadePagas());
        assertEquals(1, b.getQuantidadeGlosadas());
        assertEquals(new BigDecimal("1000.00"), b.getValorTotalEnviado());
        assertEquals(new BigDecimal("563.10"), b.getValorTotalPago());
        assertEquals(new BigDecimal("36.90"), b.getValorTotalImpostoRetido());
        assertEquals(new BigDecimal("400.00"), b.getValorTotalGlosado());
        assertEquals(new BigDecimal("6.15"), b.getPercentualRetencaoPadrao());
    }
}
