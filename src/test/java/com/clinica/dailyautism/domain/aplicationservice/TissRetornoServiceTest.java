package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import com.clinica.dailyautism.infrastructure.dto.ConfirmarRetornoTissDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoImportacaoTissDTO;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TissRetornoServiceTest {

    @Mock private FaturamentoConvenioService faturamentoConvenioService;
    @Mock private GuiaFaturamentoConvenioRepository guiaRepository;
    @Mock private ClinicaAccessHelper clinicaAccessHelper;

    @InjectMocks
    private TissRetornoService service;

    @Test
    void simularImportacao_fazMatchDeGuiasETraduzCodigoGlosaAns() {
        Clinica clinica = Clinica.builder().idClinica("c-1").build();
        Pessoa p1 = Pessoa.builder().nomePessoa("Julia Fiorini").build();
        Pessoa p2 = Pessoa.builder().nomePessoa("Pedro Silva").build();

        GuiaFaturamentoConvenio g1 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("id-g1")
                .clinica(clinica)
                .paciente(Paciente.builder().idPaciente("pac-1").pessoaPaciente(p1).build())
                .numeroLoteGuia("FAT-202611-0001")
                .numeroGuiaOperadora("99001122")
                .valorTotal(new BigDecimal("1500.00"))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO)
                .build();

        GuiaFaturamentoConvenio g2 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("id-g2")
                .clinica(clinica)
                .paciente(Paciente.builder().idPaciente("pac-2").pessoaPaciente(p2).build())
                .numeroLoteGuia("FAT-202611-0002")
                .numeroGuiaOperadora("99001133")
                .valorTotal(new BigDecimal("1000.00"))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO)
                .build();

        when(faturamentoConvenioService.listarGuias("c-1", null, "sec@clinica.com"))
                .thenReturn(List.of(g1, g2));

        String xml = """
                <?xml version="1.0" encoding="UTF-8"?>
                <ans:mensagemTISS xmlns:ans="http://www.ans.gov.br/padroes/tiss/schemas">
                  <ans:cabecalho>
                    <ans:Padrao>4.01.00</ans:Padrao>
                    <ans:origem><ans:registroANS>339679</ans:registroANS></ans:origem>
                  </ans:cabecalho>
                  <ans:operadoraParaPrestador>
                    <ans:demonstrativosRetorno>
                      <ans:demonstrativoAnaliseConta>
                        <ans:cabecalhoConta>
                          <ans:nomeOperadora>UNIMED</ans:nomeOperadora>
                          <ans:dataPagamento>2026-12-15</ans:dataPagamento>
                        </ans:cabecalhoConta>
                        <ans:dadosConta>
                          <ans:dadosProtocolo>
                            <ans:numeroLote>1020</ans:numeroLote>
                            <ans:numeroProtocolo>PROT-998</ans:numeroProtocolo>
                            <ans:relacaoGuias>
                              <ans:numeroGuiaPrestador>FAT-202611-0001</ans:numeroGuiaPrestador>
                              <ans:numeroGuiaOperadora>99001122</ans:numeroGuiaOperadora>
                              <ans:nomeBeneficiario>JULIA FIORINI</ans:nomeBeneficiario>
                              <ans:valorInformadoGuia>1500.00</ans:valorInformadoGuia>
                              <ans:valorLiberadoGuia>1500.00</ans:valorLiberadoGuia>
                              <ans:valorGlosaGuia>0.00</ans:valorGlosaGuia>
                            </ans:relacaoGuias>
                            <ans:relacaoGuias>
                              <ans:numeroGuiaPrestador>FAT-202611-0002</ans:numeroGuiaPrestador>
                              <ans:numeroGuiaOperadora>99001133</ans:numeroGuiaOperadora>
                              <ans:nomeBeneficiario>PEDRO SILVA</ans:nomeBeneficiario>
                              <ans:valorInformadoGuia>1000.00</ans:valorInformadoGuia>
                              <ans:valorLiberadoGuia>700.00</ans:valorLiberadoGuia>
                              <ans:valorGlosaGuia>300.00</ans:valorGlosaGuia>
                              <ans:motivoGlosaGuia>1702</ans:motivoGlosaGuia>
                            </ans:relacaoGuias>
                          </ans:dadosProtocolo>
                        </ans:dadosConta>
                      </ans:demonstrativoAnaliseConta>
                    </ans:demonstrativosRetorno>
                  </ans:operadoraParaPrestador>
                </ans:mensagemTISS>
                """;

        ResultadoImportacaoTissDTO res = service.simularImportacao(
                xml.getBytes(StandardCharsets.UTF_8),
                "retorno_unimed.xml",
                "c-1",
                "sec@clinica.com"
        );

        assertEquals("4.01.00", res.getVersaoTiss());
        assertEquals("UNIMED", res.getNomeOperadora());
        assertEquals(LocalDate.of(2026, 12, 15), res.getDataPagamento());
        assertEquals(2, res.getQuantidadeGuiasXml());
        assertEquals(2, res.getQuantidadeCasadas());
        assertEquals(new BigDecimal("2500.00"), res.getValorTotalInformado());
        assertEquals(new BigDecimal("2200.00"), res.getValorTotalLiberado());
        assertEquals(new BigDecimal("300.00"), res.getValorTotalGlosado());

        assertEquals(StatusGuiaFaturamento.PAGA, res.getItens().get(0).getStatusSugerido());
        assertEquals(StatusGuiaFaturamento.PAGA_PARCIALMENTE, res.getItens().get(1).getStatusSugerido());
        assertEquals("1702", res.getItens().get(1).getCodigoGlosaAns());
        assertEquals("Cobrança de procedimento em duplicidade", res.getItens().get(1).getDescricaoGlosaAns());
    }

    @Test
    void simularImportacao_bloqueiaXmlComDoctypeXxe() {
        String xxe = """
                <?xml version="1.0"?>
                <!DOCTYPE foo [ <!ENTITY xxe SYSTEM "file:///etc/passwd"> ]>
                <mensagemTISS>&xxe;</mensagemTISS>
                """;
        assertThrows(IllegalArgumentException.class, () ->
                service.simularImportacao(xxe.getBytes(StandardCharsets.UTF_8), "ataque.xml", "c-1", "sec@clinica.com")
        );
    }

    @Test
    void confirmarImportacao_aplicaStatusEGlosasEmLote() {
        Clinica clinica = Clinica.builder().idClinica("c-1").build();
        GuiaFaturamentoConvenio g1 = GuiaFaturamentoConvenio.builder()
                .idGuiaFaturamento("id-g1").clinica(clinica).valorTotal(new BigDecimal("1000.00"))
                .status(StatusGuiaFaturamento.ENVIADA_CONVENIO).build();

        when(guiaRepository.findById("id-g1")).thenReturn(Optional.of(g1));
        when(clinicaAccessHelper.validarEAcessarClinica("c-1", "sec@clinica.com")).thenReturn(clinica);

        ConfirmarRetornoTissDTO dto = ConfirmarRetornoTissDTO.builder()
                .dataPagamento(LocalDate.of(2026, 12, 15))
                .itens(List.of(
                        ConfirmarRetornoTissDTO.ItemConfirmacaoTissDTO.builder()
                                .idGuiaFaturamento("id-g1")
                                .status(StatusGuiaFaturamento.PAGA_PARCIALMENTE)
                                .valorPago(new BigDecimal("850.00"))
                                .valorGlosado(new BigDecimal("150.00"))
                                .codigoGlosaAns("1314")
                                .motivoGlosa("Guia sem assinatura do beneficiário/responsável")
                                .build()
                ))
                .build();

        service.confirmarImportacao(dto, "sec@clinica.com");

        assertEquals(StatusGuiaFaturamento.PAGA_PARCIALMENTE, g1.getStatus());
        assertEquals(new BigDecimal("850.00"), g1.getValorPago());
        assertEquals(new BigDecimal("150.00"), g1.getValorGlosado());
        assertEquals("1314", g1.getCodigoGlosaAns());
        verify(guiaRepository).saveAll(any());
    }
}
