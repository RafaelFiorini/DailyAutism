package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.GuiaFaturamentoConvenio;
import com.clinica.dailyautism.domain.entity.StatusGuiaFaturamento;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import com.clinica.dailyautism.infrastructure.dto.ConfirmarRetornoTissDTO;
import com.clinica.dailyautism.infrastructure.dto.GuiaFaturamentoDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoImportacaoTissDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoImportacaoTissDTO.ItemRetornoTissDTO;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;

/**
 * Parser e conciliador seguro de arquivos XML TISS de Retorno (Demonstrativo de Análise de Conta / Pagamento).
 * Compatível com TISS 3.05, 4.00 e 4.01 (namespace-agnóstico) com proteção contra XXE.
 */
@Service
@RequiredArgsConstructor
public class TissRetornoService {

    private static final BigDecimal TOLERANCIA_MATCH_VALOR = new BigDecimal("0.05");

    private final FaturamentoConvenioService faturamentoConvenioService;
    private final GuiaFaturamentoConvenioRepository guiaRepository;
    private final ClinicaAccessHelper clinicaAccessHelper;

    public ResultadoImportacaoTissDTO simularImportacao(
            byte[] xmlBytes,
            String nomeArquivo,
            String clinicaId,
            String emailUsuario
    ) {
        if (xmlBytes == null || xmlBytes.length == 0) {
            throw new IllegalArgumentException("O arquivo XML TISS está vazio.");
        }

        Document doc = parseXmlSeguro(xmlBytes);
        Element root = doc.getDocumentElement();

        String versaoTiss = firstTextByLocalName(root, "Padrao", "versaoPadrao");
        String registroAns = firstTextByLocalName(root, "registroANS");
        String nomeOperadora = firstTextByLocalName(root, "nomeOperadora", "razaoSocial");
        String numeroLote = firstTextByLocalName(root, "numeroLote");
        String numeroProtocolo = firstTextByLocalName(root, "numeroProtocolo");
        LocalDate dataPagamento = parseLocalDate(firstTextByLocalName(root, "dataPagamento", "dataProcessamento"));

        List<GuiaFaturamentoConvenio> guiasClinica = faturamentoConvenioService
                .listarGuias(clinicaId, null, emailUsuario)
                .stream()
                .filter(g -> g.getStatus() != StatusGuiaFaturamento.CANCELADA)
                .toList();

        List<Element> nosGuias = findElementsByLocalName(root, "relacaoGuias", "dadosGuia", "guiaMonitoramento");
        if (nosGuias.isEmpty()) {
            throw new IllegalArgumentException(
                    "Nenhuma guia encontrada no arquivo XML. Verifique se o arquivo é um Demonstrativo de Retorno / Análise de Conta no padrão TISS."
            );
        }

        List<ItemRetornoTissDTO> itens = new ArrayList<>();
        Set<String> idsJaCasados = new HashSet<>();

        BigDecimal totalInformado = BigDecimal.ZERO;
        BigDecimal totalLiberado = BigDecimal.ZERO;
        BigDecimal totalGlosado = BigDecimal.ZERO;
        int casadas = 0;

        for (Element guiaEl : nosGuias) {
            String numGuiaPrestador = firstTextByLocalName(guiaEl, "numeroGuiaPrestador");
            String numGuiaOperadora = firstTextByLocalName(guiaEl, "numeroGuiaOperadora");
            String carteirinha = firstTextByLocalName(guiaEl, "numeroCarteira", "matricula");
            String beneficiario = firstTextByLocalName(guiaEl, "nomeBeneficiario");

            BigDecimal vInformado = parseBigDecimal(firstTextByLocalName(guiaEl, "valorInformadoGuia", "valorInformadoGeral", "valorInformado"));
            BigDecimal vLiberado = parseBigDecimal(firstTextByLocalName(guiaEl, "valorLiberadoGuia", "valorLiberadoGeral", "valorLiberado"));
            BigDecimal vGlosa = parseBigDecimal(firstTextByLocalName(guiaEl, "valorGlosaGuia", "valorGlosaGeral", "valorGlosa"));

            // Se o XML informou apenas informado e liberado sem preencher glosa explicitamente
            if (vGlosa.compareTo(BigDecimal.ZERO) == 0 && vInformado.compareTo(vLiberado) > 0) {
                vGlosa = vInformado.subtract(vLiberado).setScale(2, RoundingMode.HALF_UP);
            }

            // Captura primeiro código e descrição de glosa (na guia ou nos detalhes de procedimentos)
            String codGlosa = firstTextByLocalName(guiaEl, "codigoGlosa", "motivoGlosaGuia");
            String descGlosaXml = firstTextByLocalName(guiaEl, "descricaoGlosa");
            String descGlosa = TabelaGlosaAns.descrever(codGlosa, descGlosaXml);

            StatusGuiaFaturamento statusSugerido;
            if (vGlosa.compareTo(BigDecimal.ZERO) <= 0 && vLiberado.compareTo(BigDecimal.ZERO) > 0) {
                statusSugerido = StatusGuiaFaturamento.PAGA;
            } else if (vLiberado.compareTo(BigDecimal.ZERO) > 0 && vGlosa.compareTo(BigDecimal.ZERO) > 0) {
                statusSugerido = StatusGuiaFaturamento.PAGA_PARCIALMENTE;
            } else {
                statusSugerido = StatusGuiaFaturamento.GLOSADA;
            }

            MatchResult match = localizarGuiaSistema(guiasClinica, idsJaCasados, numGuiaOperadora, numGuiaPrestador, carteirinha, vInformado);
            if (match != null) {
                idsJaCasados.add(match.guia.getIdGuiaFaturamento());
                casadas++;
            }

            totalInformado = totalInformado.add(vInformado);
            totalLiberado = totalLiberado.add(vLiberado);
            totalGlosado = totalGlosado.add(vGlosa);

            String nomePacSistema = null;
            if (match != null && match.guia.getPaciente() != null) {
                nomePacSistema = match.guia.getPaciente().getPessoaPaciente() != null
                        ? match.guia.getPaciente().getPessoaPaciente().getNomePessoa()
                        : match.guia.getPaciente().getApelidoPaciente();
            }

            itens.add(ItemRetornoTissDTO.builder()
                    .numeroGuiaPrestador(numGuiaPrestador)
                    .numeroGuiaOperadora(numGuiaOperadora)
                    .numeroCarteirinha(carteirinha)
                    .nomeBeneficiario(beneficiario)
                    .valorInformado(vInformado.setScale(2, RoundingMode.HALF_UP))
                    .valorLiberado(vLiberado.setScale(2, RoundingMode.HALF_UP))
                    .valorGlosa(vGlosa.setScale(2, RoundingMode.HALF_UP))
                    .codigoGlosaAns(codGlosa)
                    .descricaoGlosaAns(descGlosa)
                    .statusSugerido(statusSugerido)
                    .casada(match != null)
                    .criterioMatch(match != null ? match.criterio : null)
                    .idGuiaFaturamento(match != null ? match.guia.getIdGuiaFaturamento() : null)
                    .numeroLoteGuiaSistema(match != null ? match.guia.getNumeroLoteGuia() : null)
                    .nomePacienteSistema(nomePacSistema)
                    .valorTotalSistema(match != null ? match.guia.getValorTotal() : null)
                    .build());
        }

        BigDecimal totalProcessadoXml = parseBigDecimal(firstTextByLocalName(root, "valorProcessadoGeral", "valorProcessadoProtocolo"));
        if (totalProcessadoXml.compareTo(BigDecimal.ZERO) == 0) {
            totalProcessadoXml = totalInformado;
        }

        return ResultadoImportacaoTissDTO.builder()
                .nomeArquivo(nomeArquivo)
                .versaoTiss(versaoTiss)
                .registroAnsOperadora(registroAns)
                .nomeOperadora(nomeOperadora)
                .numeroLote(numeroLote)
                .numeroProtocolo(numeroProtocolo)
                .dataPagamento(dataPagamento)
                .valorTotalInformado(totalInformado.setScale(2, RoundingMode.HALF_UP))
                .valorTotalProcessado(totalProcessadoXml.setScale(2, RoundingMode.HALF_UP))
                .valorTotalLiberado(totalLiberado.setScale(2, RoundingMode.HALF_UP))
                .valorTotalGlosado(totalGlosado.setScale(2, RoundingMode.HALF_UP))
                .quantidadeGuiasXml(itens.size())
                .quantidadeCasadas(casadas)
                .quantidadeNaoEncontradas(itens.size() - casadas)
                .itens(itens)
                .build();
    }

    @Transactional
    public List<GuiaFaturamentoDTO> confirmarImportacao(
            ConfirmarRetornoTissDTO dto,
            String emailUsuario
    ) {
        if (dto == null || dto.getItens() == null || dto.getItens().isEmpty()) {
            throw new IllegalArgumentException("Nenhuma guia selecionada para aplicar o retorno TISS.");
        }

        LocalDate dataPag = dto.getDataPagamento() != null ? dto.getDataPagamento() : LocalDate.now();
        List<GuiaFaturamentoConvenio> atualizadas = new ArrayList<>();

        for (ConfirmarRetornoTissDTO.ItemConfirmacaoTissDTO item : dto.getItens()) {
            GuiaFaturamentoConvenio guia = guiaRepository.findById(item.getIdGuiaFaturamento())
                    .orElseThrow(() -> new IllegalArgumentException("Guia não encontrada: " + item.getIdGuiaFaturamento()));

            clinicaAccessHelper.validarEAcessarClinica(
                    guia.getClinica() != null ? guia.getClinica().getIdClinica() : null,
                    emailUsuario
            );

            StatusGuiaFaturamento st = item.getStatus();
            guia.setStatus(st);
            guia.setValorPago(item.getValorPago() != null ? item.getValorPago() : BigDecimal.ZERO);
            guia.setValorGlosado(item.getValorGlosado() != null ? item.getValorGlosado() : BigDecimal.ZERO);
            if (st == StatusGuiaFaturamento.PAGA || st == StatusGuiaFaturamento.PAGA_PARCIALMENTE) {
                guia.setDataPagamento(dataPag);
            }
            if (item.getCodigoGlosaAns() != null && !item.getCodigoGlosaAns().isBlank()) {
                guia.setCodigoGlosaAns(item.getCodigoGlosaAns().trim());
            }
            if (item.getMotivoGlosa() != null && !item.getMotivoGlosa().isBlank()) {
                guia.setMotivoGlosa(item.getMotivoGlosa().trim());
            }
            atualizadas.add(guia);
        }

        guiaRepository.saveAll(atualizadas);
        return atualizadas.stream().map(GuiaFaturamentoDTO::create).toList();
    }

    private MatchResult localizarGuiaSistema(
            List<GuiaFaturamentoConvenio> guias,
            Set<String> jaUsadas,
            String numOperadora,
            String numPrestador,
            String carteirinha,
            BigDecimal valorInformado
    ) {
        // 1. Match por número da guia da operadora
        if (numOperadora != null && !numOperadora.isBlank()) {
            for (GuiaFaturamentoConvenio g : guias) {
                if (jaUsadas.contains(g.getIdGuiaFaturamento())) continue;
                if (numOperadora.trim().equalsIgnoreCase(safeTrim(g.getNumeroGuiaOperadora()))) {
                    return new MatchResult(g, "Nº Guia Operadora");
                }
            }
        }
        // 2. Match por número do lote/guia do prestador (nosso numeroLoteGuia)
        if (numPrestador != null && !numPrestador.isBlank()) {
            for (GuiaFaturamentoConvenio g : guias) {
                if (jaUsadas.contains(g.getIdGuiaFaturamento())) continue;
                if (numPrestador.trim().equalsIgnoreCase(safeTrim(g.getNumeroLoteGuia()))) {
                    return new MatchResult(g, "Nº Guia Prestador");
                }
            }
        }
        // 3. Match por carteirinha + valor aproximado
        if (carteirinha != null && !carteirinha.isBlank()) {
            String cartLimpa = carteirinha.replaceAll("\\D", "");
            for (GuiaFaturamentoConvenio g : guias) {
                if (jaUsadas.contains(g.getIdGuiaFaturamento())) continue;
                String gCart = safeTrim(g.getNumeroCarteirinha()).replaceAll("\\D", "");
                if (!cartLimpa.isEmpty() && cartLimpa.equals(gCart) && g.getValorTotal() != null) {
                    if (g.getValorTotal().subtract(valorInformado).abs().compareTo(TOLERANCIA_MATCH_VALOR) <= 0) {
                        return new MatchResult(g, "Carteirinha + Valor");
                    }
                }
            }
        }
        return null;
    }

    private Document parseXmlSeguro(byte[] xmlBytes) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setFeature("http://xml.org/sax/features/external-general-entities", false);
            factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false);
            factory.setXIncludeAware(false);
            factory.setExpandEntityReferences(false);
            DocumentBuilder builder = factory.newDocumentBuilder();
            return builder.parse(new ByteArrayInputStream(xmlBytes));
        } catch (Exception e) {
            throw new IllegalArgumentException("Arquivo XML inválido ou malformado: " + e.getMessage());
        }
    }

    private List<Element> findElementsByLocalName(Element root, String... localNames) {
        Set<String> targets = new HashSet<>(Arrays.asList(localNames));
        List<Element> found = new ArrayList<>();
        NodeList all = root.getElementsByTagName("*");
        for (int i = 0; i < all.getLength(); i++) {
            Node n = all.item(i);
            if (n instanceof Element el) {
                String local = el.getLocalName() != null ? el.getLocalName() : el.getNodeName();
                if (targets.contains(local)) {
                    found.add(el);
                }
            }
        }
        return found;
    }

    private String firstTextByLocalName(Element parent, String... localNames) {
        for (String target : localNames) {
            NodeList all = parent.getElementsByTagName("*");
            for (int i = 0; i < all.getLength(); i++) {
                Node n = all.item(i);
                if (n instanceof Element el) {
                    String local = el.getLocalName() != null ? el.getLocalName() : el.getNodeName();
                    if (target.equals(local)) {
                        String text = el.getTextContent();
                        if (text != null && !text.isBlank()) {
                            return text.trim();
                        }
                    }
                }
            }
        }
        return null;
    }

    private static BigDecimal parseBigDecimal(String raw) {
        if (raw == null || raw.isBlank()) return BigDecimal.ZERO;
        try {
            return new BigDecimal(raw.trim().replace(",", "."));
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }

    private static LocalDate parseLocalDate(String raw) {
        if (raw == null || raw.isBlank()) return null;
        try {
            return LocalDate.parse(raw.trim().substring(0, Math.min(10, raw.trim().length())));
        } catch (Exception e) {
            return null;
        }
    }

    private static String safeTrim(String s) {
        return s == null ? "" : s.trim();
    }

    private record MatchResult(GuiaFaturamentoConvenio guia, String criterio) {}
}
