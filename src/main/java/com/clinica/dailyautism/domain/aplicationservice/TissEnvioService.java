package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Gerador de arquivos de envio para convênios:
 * 1. XML TISS 4.01.00 (Lote de Guias SP/SADT com epílogo MD5 oficial da ANS) — para portais como UNIMED.
 * 2. Pacote ZIP do Borderô (XML TISS + Resumo CSV + todos os PDFs assinados das guias) — para envio por e-mail ou portal.
 */
@Service
@RequiredArgsConstructor
public class TissEnvioService {

    private static final String VERSAO_TISS = "4.01.00";
    private static final DateTimeFormatter ISO_DATE = DateTimeFormatter.ISO_LOCAL_DATE;
    private static final DateTimeFormatter ISO_TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final GuiaFaturamentoConvenioRepository guiaRepository;
    private final ClinicaAccessHelper clinicaAccessHelper;
    private final GuiaPdfService guiaPdfService;

    public byte[] gerarXmlLoteGuias(List<String> idsGuias, String numeroLoteCustom, String emailUsuario) {
        List<GuiaFaturamentoConvenio> guias = carregarGuiasOrdenadas(idsGuias, emailUsuario);
        String xml = construirXmlTiss(guias, numeroLoteCustom);
        return xml.getBytes(StandardCharsets.UTF_8);
    }

    public byte[] gerarPacoteZipBordero(List<String> idsGuias, String numeroLoteCustom, String emailUsuario) {
        List<GuiaFaturamentoConvenio> guias = carregarGuiasOrdenadas(idsGuias, emailUsuario);
        String loteRef = resolverNumeroLote(guias, numeroLoteCustom);

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ZipOutputStream zos = new ZipOutputStream(baos, StandardCharsets.UTF_8)) {

            // 1. XML TISS 4.01.00
            String xml = construirXmlTiss(guias, loteRef);
            zos.putNextEntry(new ZipEntry("lote-tiss-" + sanitizarNomeArquivo(loteRef) + ".xml"));
            zos.write(xml.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 2. Planilha CSV de resumo do borderô (pronta para Excel / conferência por e-mail)
            String csv = construirCsvResumo(guias, loteRef);
            zos.putNextEntry(new ZipEntry("resumo-bordero-" + sanitizarNomeArquivo(loteRef) + ".csv"));
            // BOM UTF-8 para abrir com acentos perfeitos no Excel em português
            zos.write(new byte[]{(byte) 0xEF, (byte) 0xBB, (byte) 0xBF});
            zos.write(csv.getBytes(StandardCharsets.UTF_8));
            zos.closeEntry();

            // 3. PDFs individuais de cada guia do borderô
            int seq = 1;
            for (GuiaFaturamentoConvenio g : guias) {
                try {
                    byte[] pdfBytes = guiaPdfService.carregarOuRegerar(g);
                    if (pdfBytes != null && pdfBytes.length > 0) {
                        String nomePac = extrairNomePaciente(g);
                        String fileName = String.format(
                                "guias-pdf/%02d-%s-%s.pdf",
                                seq++,
                                sanitizarNomeArquivo(g.getNumeroLoteGuia()),
                                sanitizarNomeArquivo(nomePac)
                        );
                        zos.putNextEntry(new ZipEntry(fileName));
                        zos.write(pdfBytes);
                        zos.closeEntry();
                    }
                } catch (Exception ignored) {
                    // Se uma guia não tiver PDF disponível, mantém o restante do pacote íntegro
                }
            }

            zos.finish();
            return baos.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("Erro ao gerar pacote ZIP do borderô: " + e.getMessage(), e);
        }
    }

    private List<GuiaFaturamentoConvenio> carregarGuiasOrdenadas(List<String> idsGuias, String emailUsuario) {
        if (idsGuias == null || idsGuias.isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos uma guia para exportação.");
        }
        List<GuiaFaturamentoConvenio> guias = new ArrayList<>();
        for (String id : idsGuias) {
            GuiaFaturamentoConvenio g = guiaRepository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Guia não encontrada: " + id));
            clinicaAccessHelper.validarEAcessarClinica(
                    g.getClinica() != null ? g.getClinica().getIdClinica() : null,
                    emailUsuario
            );
            guias.add(g);
        }
        return guias;
    }

    private String construirXmlTiss(List<GuiaFaturamentoConvenio> guias, String numeroLoteCustom) {
        GuiaFaturamentoConvenio ref = guias.get(0);
        Clinica clinica = ref.getClinica();
        PlanoSaude plano = ref.getPlanoSaude();

        String loteNum = resolverNumeroLote(guias, numeroLoteCustom);
        String sequencial = String.valueOf(System.currentTimeMillis() % 1_000_000_000L);
        String dataHoje = LocalDate.now().format(ISO_DATE);
        String horaAgora = LocalTime.now().format(ISO_TIME);

        String cnpjClinica = clinica != null && clinica.getCnpjClinica() != null
                ? clinica.getCnpjClinica().replaceAll("\\D", "")
                : "00000000000000";
        String nomeClinica = clinica != null && clinica.getNomeClinica() != null
                ? clinica.getNomeClinica()
                : "CLINICA";
        String cnesClinica = clinica != null && clinica.getCnes() != null && !clinica.getCnes().isBlank()
                ? clinica.getCnes().replaceAll("\\D", "")
                : "0000000";
        String regAns = plano != null && plano.getAnsReg() != null && !plano.getAnsReg().isBlank()
                ? plano.getAnsReg().replaceAll("\\D", "")
                : "000000";

        StringBuilder conteudoParaHash = new StringBuilder();
        StringBuilder sb = new StringBuilder();
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        sb.append("<ans:mensagemTISS xmlns:ans=\"http://www.ans.gov.br/padroes/tiss/schemas\" ")
          .append("xmlns:xsi=\"http://www.w3.org/2001/XMLSchema-instance\">\n");

        // Cabeçalho TISS
        sb.append("  <ans:cabecalho>\n");
        sb.append("    <ans:identificacaoTransacao>\n");
        appendTag(sb, conteudoParaHash, "      ", "ans:tipoTransacao", "ENVIO_LOTE_GUIAS");
        appendTag(sb, conteudoParaHash, "      ", "ans:sequencialTransacao", sequencial);
        appendTag(sb, conteudoParaHash, "      ", "ans:dataRegistroTransacao", dataHoje);
        appendTag(sb, conteudoParaHash, "      ", "ans:horaRegistroTransacao", horaAgora);
        sb.append("    </ans:identificacaoTransacao>\n");
        sb.append("    <ans:origem>\n");
        sb.append("      <ans:identificacaoPrestador>\n");
        appendTag(sb, conteudoParaHash, "        ", "ans:CNPJ", cnpjClinica);
        sb.append("      </ans:identificacaoPrestador>\n");
        sb.append("    </ans:origem>\n");
        sb.append("    <ans:destino>\n");
        appendTag(sb, conteudoParaHash, "      ", "ans:registroANS", regAns);
        sb.append("    </ans:destino>\n");
        appendTag(sb, conteudoParaHash, "    ", "ans:Padrao", VERSAO_TISS);
        sb.append("  </ans:cabecalho>\n");

        // Corpo — Lote de Guias SP/SADT
        sb.append("  <ans:prestadorParaOperadora>\n");
        sb.append("    <ans:loteGuias>\n");
        appendTag(sb, conteudoParaHash, "      ", "ans:numeroLote", loteNum);
        sb.append("      <ans:guiasTISS>\n");

        for (GuiaFaturamentoConvenio g : guias) {
            String numGuiaPrestador = g.getNumeroLoteGuia() != null ? g.getNumeroLoteGuia() : g.getIdGuiaFaturamento();
            String numGuiaOp = g.getNumeroGuiaOperadora() != null ? g.getNumeroGuiaOperadora() : "";
            String carteirinha = g.getNumeroCarteirinha() != null ? g.getNumeroCarteirinha() : "";
            String nomePac = extrairNomePaciente(g);
            BigDecimal valorTotal = g.getValorTotal() != null ? g.getValorTotal().setScale(2, RoundingMode.HALF_UP) : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

            sb.append("        <ans:guiaSP-SADT>\n");
            sb.append("          <ans:cabecalhoGuia>\n");
            appendTag(sb, conteudoParaHash, "            ", "ans:registroANS", regAns);
            appendTag(sb, conteudoParaHash, "            ", "ans:numeroGuiaPrestador", numGuiaPrestador);
            sb.append("          </ans:cabecalhoGuia>\n");

            if (!numGuiaOp.isBlank()) {
                sb.append("          <ans:dadosAutorizacao>\n");
                appendTag(sb, conteudoParaHash, "            ", "ans:numeroGuiaOperadora", numGuiaOp);
                sb.append("          </ans:dadosAutorizacao>\n");
            }

            sb.append("          <ans:dadosBeneficiario>\n");
            appendTag(sb, conteudoParaHash, "            ", "ans:numeroCarteira", carteirinha);
            appendTag(sb, conteudoParaHash, "            ", "ans:atendimentoRN", "N");
            appendTag(sb, conteudoParaHash, "            ", "ans:nomeBeneficiario", nomePac);
            sb.append("          </ans:dadosBeneficiario>\n");

            sb.append("          <ans:dadosExecutante>\n");
            sb.append("            <ans:contratadoExecutante>\n");
            appendTag(sb, conteudoParaHash, "              ", "ans:cnpjContratado", cnpjClinica);
            appendTag(sb, conteudoParaHash, "              ", "ans:nomeContratado", nomeClinica);
            sb.append("            </ans:contratadoExecutante>\n");
            appendTag(sb, conteudoParaHash, "            ", "ans:CNES", cnesClinica);
            sb.append("          </ans:dadosExecutante>\n");

            sb.append("          <ans:dadosAtendimento>\n");
            appendTag(sb, conteudoParaHash, "            ", "ans:tipoAtendimento", "04");
            appendTag(sb, conteudoParaHash, "            ", "ans:indicacaoAcidente", "9");
            sb.append("          </ans:dadosAtendimento>\n");

            List<GuiaFaturamentoItem> itens = g.getItens() == null
                    ? List.of()
                    : g.getItens().stream().filter(i -> i.getAtivo() == null || i.getAtivo()).toList();

            if (!itens.isEmpty()) {
                sb.append("          <ans:procedimentosExecutados>\n");
                int seqItem = 1;
                for (GuiaFaturamentoItem item : itens) {
                    String dataExec = item.getDataHoraAtendimento() != null
                            ? item.getDataHoraAtendimento().toLocalDate().format(ISO_DATE)
                            : dataHoje;
                    String codTuss = (item.getCompromisso() != null
                            && item.getCompromisso().getTipoCompromisso() != null
                            && item.getCompromisso().getTipoCompromisso().getCodigoTuss() != null
                            && !item.getCompromisso().getTipoCompromisso().getCodigoTuss().isBlank())
                            ? item.getCompromisso().getTipoCompromisso().getCodigoTuss().trim()
                            : "50000470";
                    String descProc = item.getTipoCompromissoNome() != null ? item.getTipoCompromissoNome() : "Sessão Terapêutica";
                    BigDecimal vUnit = item.getValorUnitarioConvenio() != null
                            ? item.getValorUnitarioConvenio().setScale(2, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

                    sb.append("            <ans:procedimentoExecutado>\n");
                    appendTag(sb, conteudoParaHash, "              ", "ans:sequencialItem", String.valueOf(seqItem++));
                    appendTag(sb, conteudoParaHash, "              ", "ans:dataExecucao", dataExec);
                    sb.append("              <ans:procedimento>\n");
                    appendTag(sb, conteudoParaHash, "                ", "ans:codigoTabela", "22");
                    appendTag(sb, conteudoParaHash, "                ", "ans:codigoProcedimento", codTuss);
                    appendTag(sb, conteudoParaHash, "                ", "ans:descricaoProcedimento", descProc);
                    sb.append("              </ans:procedimento>\n");
                    appendTag(sb, conteudoParaHash, "              ", "ans:quantidadeExecutada", "1");
                    appendTag(sb, conteudoParaHash, "              ", "ans:valorUnitario", vUnit.toPlainString());
                    appendTag(sb, conteudoParaHash, "              ", "ans:valorTotal", vUnit.toPlainString());
                    sb.append("            </ans:procedimentoExecutado>\n");
                }
                sb.append("          </ans:procedimentosExecutados>\n");
            }

            sb.append("          <ans:valorTotal>\n");
            appendTag(sb, conteudoParaHash, "            ", "ans:valorProcedimentos", valorTotal.toPlainString());
            appendTag(sb, conteudoParaHash, "            ", "ans:valorTotalGeral", valorTotal.toPlainString());
            sb.append("          </ans:valorTotal>\n");
            sb.append("        </ans:guiaSP-SADT>\n");
        }

        sb.append("      </ans:guiasTISS>\n");
        sb.append("    </ans:loteGuias>\n");
        sb.append("  </ans:prestadorParaOperadora>\n");

        // Epílogo com Hash MD5 exigido pela ANS
        String hashMd5 = calcularMd5Hex(conteudoParaHash.toString());
        sb.append("  <ans:epilogo>\n");
        sb.append("    <ans:hash>").append(hashMd5).append("</ans:hash>\n");
        sb.append("  </ans:epilogo>\n");
        sb.append("</ans:mensagemTISS>\n");

        return sb.toString();
    }

    private String construirCsvResumo(List<GuiaFaturamentoConvenio> guias, String loteRef) {
        StringBuilder csv = new StringBuilder();
        csv.append("Protocolo Bordero;Numero Guia;Numero Guia Operadora;Plano;Paciente;Carteirinha;Competencia Inicio;Competencia Fim;Qtd Sessoes;Especialidades;Valor Bruto (R$)\n");
        for (GuiaFaturamentoConvenio g : guias) {
            List<GuiaFaturamentoItem> itens = g.getItens() == null
                    ? List.of()
                    : g.getItens().stream().filter(i -> i.getAtivo() == null || i.getAtivo()).toList();

            String resumoEsp = itens.stream()
                    .collect(Collectors.groupingBy(
                            i -> i.getTipoCompromissoNome() != null ? i.getTipoCompromissoNome() : "Sessao",
                            LinkedHashMap::new,
                            Collectors.counting()
                    ))
                    .entrySet().stream()
                    .map(e -> e.getValue() + "x " + e.getKey())
                    .collect(Collectors.joining(", "));

            csv.append(limparCsv(loteRef)).append(';')
               .append(limparCsv(g.getNumeroLoteGuia())).append(';')
               .append(limparCsv(g.getNumeroGuiaOperadora())).append(';')
               .append(limparCsv(g.getPlanoSaude() != null ? g.getPlanoSaude().getNomePlano() : "")).append(';')
               .append(limparCsv(extrairNomePaciente(g))).append(';')
               .append(limparCsv(g.getNumeroCarteirinha())).append(';')
               .append(g.getCompetenciaInicio() != null ? g.getCompetenciaInicio() : "").append(';')
               .append(g.getCompetenciaFim() != null ? g.getCompetenciaFim() : "").append(';')
               .append(itens.size()).append(';')
               .append(limparCsv(resumoEsp)).append(';')
               .append(g.getValorTotal() != null ? g.getValorTotal().setScale(2, RoundingMode.HALF_UP).toPlainString().replace('.', ',') : "0,00")
               .append('\n');
        }
        return csv.toString();
    }

    private static void appendTag(StringBuilder xml, StringBuilder hashBuf, String indent, String tag, String value) {
        String safe = value == null ? "" : value;
        xml.append(indent).append('<').append(tag).append('>')
           .append(escapeXml(safe))
           .append("</").append(tag).append(">\n");
        hashBuf.append(safe);
    }

    private static String escapeXml(String s) {
        return s.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&apos;");
    }

    private static String calcularMd5Hex(String content) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] digest = md.digest(content.getBytes(StandardCharsets.ISO_8859_1));
            StringBuilder hex = new StringBuilder(digest.length * 2);
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception e) {
            throw new IllegalStateException("Falha ao calcular hash MD5 do epílogo TISS", e);
        }
    }

    private static String resolverNumeroLote(List<GuiaFaturamentoConvenio> guias, String numeroLoteCustom) {
        if (numeroLoteCustom != null && !numeroLoteCustom.isBlank()) {
            return numeroLoteCustom.trim();
        }
        String prot = guias.get(0).getProtocoloLoteEnvio();
        if (prot != null && !prot.isBlank()) {
            return prot.trim();
        }
        return "LOTE-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
    }

    private static String extrairNomePaciente(GuiaFaturamentoConvenio g) {
        if (g.getPaciente() == null) return "Paciente";
        if (g.getPaciente().getPessoaPaciente() != null && g.getPaciente().getPessoaPaciente().getNomePessoa() != null) {
            return g.getPaciente().getPessoaPaciente().getNomePessoa();
        }
        return g.getPaciente().getApelidoPaciente() != null ? g.getPaciente().getApelidoPaciente() : "Paciente";
    }

    private static String sanitizarNomeArquivo(String s) {
        if (s == null || s.isBlank()) return "arquivo";
        return s.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String limparCsv(String s) {
        if (s == null) return "";
        return s.replace(";", ",").replace("\n", " ").replace("\r", " ").trim();
    }
}
