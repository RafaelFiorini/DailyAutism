package com.clinica.dailyautism.domain.aplicationservice;

import java.util.Map;

/**
 * Dicionário resumido dos códigos oficiais de glosa mais frequentes da Tabela 38 (ANS - Padrão TISS).
 */
public final class TabelaGlosaAns {

    private static final Map<String, String> CODIGOS = Map.ofEntries(
            Map.entry("1001", "Número da carteira inválido"),
            Map.entry("1002", "Número do Cartão Nacional de Saúde inválido"),
            Map.entry("1003", "A admissão do beneficiário no prestador ocorreu antes da inclusão no plano"),
            Map.entry("1004", "Solicitação anterior à inclusão do beneficiário"),
            Map.entry("1005", "Atendimento anterior à inclusão do beneficiário"),
            Map.entry("1006", "Atendimento após o desligamento do beneficiário"),
            Map.entry("1007", "Atendimento dentro da carência do beneficiário"),
            Map.entry("1008", "Assinatura divergente"),
            Map.entry("1009", "Beneficiário com pagamento em aberto"),
            Map.entry("1010", "Assinatura do titular / responsável inexistente"),
            Map.entry("1011", "Identificação do beneficiário não consistente"),
            Map.entry("1012", "Serviço profissional hospitalar não é coberto pelo plano do beneficiário"),
            Map.entry("1015", "Beneficiário não possui cobertura"),
            Map.entry("1201", "Atendimento fora da vigência do contrato com o credenciado"),
            Map.entry("1202", "Número do CNES inválido"),
            Map.entry("1203", "Código prestador inválido"),
            Map.entry("1301", "Tipo guia inválido"),
            Map.entry("1302", "Código tipo do faturamento inválido"),
            Map.entry("1304", "Cobrança fora do prazo de validade"),
            Map.entry("1307", "Número da guia inválido"),
            Map.entry("1308", "Guia já apresentada"),
            Map.entry("1313", "Guia com rasura"),
            Map.entry("1314", "Guia sem assinatura do beneficiário/responsável"),
            Map.entry("1315", "Guia sem data do ato cirúrgico/atendimento"),
            Map.entry("1317", "Falta assinatura do profissional executante"),
            Map.entry("1401", "Acomodação não autorizada"),
            Map.entry("1402", "Procedimento não autorizado"),
            Map.entry("1403", "Não existe informação sobre a senha de autorização do procedimento"),
            Map.entry("1404", "Não existe guia de autorização relacionada"),
            Map.entry("1405", "Data de validade da senha é anterior à data do atendimento"),
            Map.entry("1406", "Número da senha informado diferente do liberado"),
            Map.entry("1407", "Serviço solicitado não possui cobertura"),
            Map.entry("1408", "Quantidade de serviço solicitada acima da autorizada"),
            Map.entry("1701", "Cobrança fora do prazo estipulado no contrato"),
            Map.entry("1702", "Cobrança de procedimento em duplicidade"),
            Map.entry("1703", "Horário do atendimento não está na faixa de urgência/emergência"),
            Map.entry("1704", "Valor cobrado superior ao acordado em tabela"),
            Map.entry("1705", "Valor apresentado a maior"),
            Map.entry("1706", "Procedimento não compatível com a especialidade / CBO"),
            Map.entry("1707", "Ausência de assinatura / carimbo do executante"),
            Map.entry("1801", "Procedimento inválido"),
            Map.entry("1802", "Procedimento incompatível com o sexo do beneficiário"),
            Map.entry("1803", "Idade do beneficiário incompatível com o procedimento"),
            Map.entry("1804", "Número de sessões excede o limite contratual / autorizado"),
            Map.entry("1805", "Procedimento já pago anteriormente"),
            Map.entry("2001", "Ausência de laudo / justificativa técnica"),
            Map.entry("2002", "Ausência de pedido médico"),
            Map.entry("3001", "Mensagem eletrônica fora do padrão TISS"),
            Map.entry("3002", "Não foi possível validar o arquivo XML (Schema)"),
            Map.entry("3003", "Hash inválido")
    );

    private TabelaGlosaAns() {}

    public static String descrever(String codigo, String descricaoFallbackXml) {
        if (descricaoFallbackXml != null && !descricaoFallbackXml.isBlank()) {
            return descricaoFallbackXml.trim();
        }
        if (codigo == null || codigo.isBlank()) {
            return null;
        }
        return CODIGOS.getOrDefault(codigo.trim(), "Código de glosa ANS " + codigo.trim());
    }
}
