package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TissEnvioServiceTest {

    @Mock private GuiaFaturamentoConvenioRepository guiaRepository;
    @Mock private ClinicaAccessHelper clinicaAccessHelper;
    @Mock private GuiaPdfService guiaPdfService;

    @InjectMocks
    private TissEnvioService service;

    private GuiaFaturamentoConvenio criarGuiaExemplo() {
        Clinica clinica = Clinica.builder()
                .idClinica("c-1")
                .nomeClinica("Clinica Atenzzione")
                .cnpjClinica("12345678000199")
                .cnes("7654321")
                .build();
        PlanoSaude plano = PlanoSaude.builder()
                .idPlanoSaude("pl-1")
                .nomePlano("UNIMED")
                .ansReg("339679")
                .build();
        Pessoa pessoa = Pessoa.builder().nomePessoa("Julia Fiorini").build();
        Paciente paciente = Paciente.builder().idPaciente("pac-1").pessoaPaciente(pessoa).build();
        TipoCompromisso tipo = TipoCompromisso.builder().nomeTipo("Psicologia").codigoTuss("50000470").build();
        Compromisso comp = Compromisso.builder().idCompromisso("cmp-1").tipoCompromisso(tipo).build();

        GuiaFaturamentoItem item = GuiaFaturamentoItem.builder()
                .idGuiaItem("item-1")
                .compromisso(comp)
                .dataHoraAtendimento(LocalDateTime.of(2026, 11, 10, 14, 0))
                .tipoCompromissoNome("Psicologia")
                .valorUnitarioConvenio(new BigDecimal("150.00"))
                .build();

        return GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("g-1")
                .clinica(clinica)
                .planoSaude(plano)
                .paciente(paciente)
                .numeroLoteGuia("FAT-202611-0001")
                .numeroGuiaOperadora("88776655")
                .numeroCarteirinha("00123456789")
                .protocoloLoteEnvio("BORD-20261205-ABC123")
                .competenciaInicio(LocalDate.of(2026, 11, 1))
                .competenciaFim(LocalDate.of(2026, 11, 30))
                .valorTotal(new BigDecimal("150.00"))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO)
                .itens(List.of(item))
                .build();
    }

    @Test
    void gerarXmlLoteGuias_produzXmlTiss401ValidoComHashMd5() {
        GuiaFaturamentoConvenio guia = criarGuiaExemplo();
        when(guiaRepository.findById("g-1")).thenReturn(Optional.of(guia));
        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(guia.getClinica());

        byte[] xmlBytes = service.gerarXmlLoteGuias(List.of("g-1"), null, "sec@clinica.com");
        String xml = new String(xmlBytes, StandardCharsets.UTF_8);

        assertTrue(xml.contains("<ans:Padrao>4.01.00</ans:Padrao>"));
        assertTrue(xml.contains("<ans:registroANS>339679</ans:registroANS>"));
        assertTrue(xml.contains("<ans:CNES>7654321</ans:CNES>"));
        assertTrue(xml.contains("<ans:numeroGuiaPrestador>FAT-202611-0001</ans:numeroGuiaPrestador>"));
        assertTrue(xml.contains("<ans:codigoProcedimento>50000470</ans:codigoProcedimento>"));
        assertTrue(xml.contains("<ans:valorTotalGeral>150.00</ans:valorTotalGeral>"));
        assertTrue(xml.matches("(?s).*<ans:hash>[0-9a-f]{32}</ans:hash>.*"));
    }

    @Test
    void gerarPacoteZipBordero_contemXmlCsvEPdfDaGuia() throws Exception {
        GuiaFaturamentoConvenio guia = criarGuiaExemplo();
        when(guiaRepository.findById("g-1")).thenReturn(Optional.of(guia));
        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(guia.getClinica());
        when(guiaPdfService.carregarOuRegerar(any())).thenReturn("%PDF-1.4 fake".getBytes(StandardCharsets.UTF_8));

        byte[] zipBytes = service.gerarPacoteZipBordero(List.of("g-1"), null, "sec@clinica.com");
        Set<String> nomes = new HashSet<>();
        try (ZipInputStream zis = new ZipInputStream(new ByteArrayInputStream(zipBytes))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                nomes.add(entry.getName());
            }
        }

        assertTrue(nomes.stream().anyMatch(n -> n.endsWith(".xml")));
        assertTrue(nomes.stream().anyMatch(n -> n.endsWith(".csv")));
        assertTrue(nomes.stream().anyMatch(n -> n.startsWith("guias-pdf/") && n.endsWith(".pdf")));
    }
}
