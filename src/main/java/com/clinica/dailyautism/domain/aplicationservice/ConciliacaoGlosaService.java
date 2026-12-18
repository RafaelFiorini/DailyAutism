package com.clinica.dailyautism.domain.aplicationservice;

import com.clinica.dailyautism.domain.entity.*;
import com.clinica.dailyautism.domain.repository.ClinicaPlanoSaudeRepository;
import com.clinica.dailyautism.domain.repository.GuiaFaturamentoConvenioRepository;
import com.clinica.dailyautism.infrastructure.dto.ConfirmarConciliacaoBorderoDTO;
import com.clinica.dailyautism.infrastructure.dto.GuiaFaturamentoDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoConciliacaoBorderoDTO;
import com.clinica.dailyautism.infrastructure.dto.ResultadoConciliacaoBorderoDTO.*;
import com.clinica.dailyautism.infrastructure.dto.SimularConciliacaoBorderoDTO;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Motor de conciliação de borderôs de convênio e rastreamento de glosas.
 * Executa sempre duas análises simultâneas (Valor Bruto vs. Valor Líquido com retenção de impostos)
 * para que a secretaria visualize imediatamente se a diferença é retenção tributária, glosa integral
 * ou glosa parcial por sessão/especialidade.
 */
@Service
@RequiredArgsConstructor
public class ConciliacaoGlosaService {

    private static final BigDecimal RETENCAO_PADRAO_FALLBACK = new BigDecimal("6.15");
    private static final BigDecimal TOLERANCIA_PADRAO = new BigDecimal("0.05");
    private static final BigDecimal CEM = new BigDecimal("100");
    private static final int MAX_CENARIOS_RETORNADOS = 5;
    private static final int MAX_CANDIDATOS_BUSCA = 25;
    private static final int MAX_NOS_BUSCA = 250_000;

    private final GuiaFaturamentoConvenioRepository guiaRepository;
    private final ClinicaPlanoSaudeRepository clinicaPlanoSaudeRepository;
    private final FaturamentoConvenioService faturamentoConvenioService;
    private final ClinicaAccessHelper clinicaAccessHelper;

    public ResultadoConciliacaoBorderoDTO simularConciliacao(
            SimularConciliacaoBorderoDTO dto,
            String emailUsuario
    ) {
        if (dto == null || dto.getValorRecebido() == null || dto.getValorRecebido().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Informe um valor recebido maior que zero para simular a conciliação.");
        }

        List<GuiaFaturamentoConvenio> guias = resolverGuiasBordero(dto, emailUsuario);
        if (guias.isEmpty()) {
            throw new IllegalArgumentException("Nenhuma guia enviada pendente encontrada para os filtros informados.");
        }

        BigDecimal tolerancia = dto.getTolerancia() != null && dto.getTolerancia().compareTo(BigDecimal.ZERO) >= 0
                ? dto.getTolerancia()
                : TOLERANCIA_PADRAO;

        BigDecimal percentualRetencao = resolverPercentualRetencao(dto, guias);
        BigDecimal totalBruto = guias.stream()
                .map(g -> g.getValorTotal() != null ? g.getValorTotal() : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        BigDecimal valorRecebido = dto.getValorRecebido().setScale(2, RoundingMode.HALF_UP);
        BigDecimal diferencaBruta = totalBruto.subtract(valorRecebido).setScale(2, RoundingMode.HALF_UP);

        AnaliseConciliacaoDTO visaoBruta = executarAnalise(
                guias, valorRecebido, BigDecimal.ZERO, tolerancia, "BRUTO",
                "Visão A — Valor Bruto (sem retenção de impostos)"
        );

        AnaliseConciliacaoDTO visaoLiquida = executarAnalise(
                guias, valorRecebido, percentualRetencao, tolerancia, "LIQUIDO",
                "Visão B — Valor Líquido (com retenção de " + percentualRetencao.stripTrailingZeros().toPlainString() + "% de impostos)"
        );

        return ResultadoConciliacaoBorderoDTO.builder()
                .quantidadeGuiasAnalisadas(guias.size())
                .valorTotalBrutoEnviado(totalBruto)
                .valorRecebido(valorRecebido)
                .diferencaBruta(diferencaBruta)
                .percentualRetencaoUtilizado(percentualRetencao)
                .toleranciaUtilizada(tolerancia)
                .visaoBruta(visaoBruta)
                .visaoLiquida(visaoLiquida)
                .build();
    }

    @Transactional
    public List<GuiaFaturamentoDTO> confirmarConciliacao(
            ConfirmarConciliacaoBorderoDTO dto,
            String emailUsuario
    ) {
        if (dto == null || dto.getIdsGuiasPagas() == null || dto.getIdsGuiasPagas().isEmpty()) {
            throw new IllegalArgumentException("Informe ao menos uma guia paga para confirmar a conciliação.");
        }

        LocalDate dataPagamento = dto.getDataPagamento() != null ? dto.getDataPagamento() : LocalDate.now();
        BigDecimal percRetencao = dto.isAplicarRetencaoImposto() && dto.getPercentualRetencao() != null
                ? dto.getPercentualRetencao()
                : BigDecimal.ZERO;
        String motivoPadrao = (dto.getMotivoGlosaPadrao() != null && !dto.getMotivoGlosaPadrao().isBlank())
                ? dto.getMotivoGlosaPadrao().trim()
                : "Glosa identificada na conciliação do borderô";

        List<GuiaFaturamentoConvenio> atualizadas = new ArrayList<>();

        for (String idPaga : dto.getIdsGuiasPagas()) {
            GuiaFaturamentoConvenio guia = carregarComAcesso(idPaga, emailUsuario);
            BigDecimal bruto = guia.getValorTotal() != null ? guia.getValorTotal() : BigDecimal.ZERO;
            BigDecimal imposto = calcularImposto(bruto, percRetencao);
            BigDecimal liquido = bruto.subtract(imposto).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);

            guia.setStatus(StatusGuiaFaturamento.PAGA);
            guia.setDataPagamento(dataPagamento);
            guia.setValorImpostoRetido(imposto);
            guia.setValorPago(liquido);
            guia.setValorGlosado(BigDecimal.ZERO);
            atualizadas.add(guia);
        }

        if (dto.getIdsGuiasGlosadas() != null) {
            Set<String> idsPagasSet = new HashSet<>(dto.getIdsGuiasPagas());
            for (String idGlosa : dto.getIdsGuiasGlosadas()) {
                if (idsPagasSet.contains(idGlosa)) continue;
                GuiaFaturamentoConvenio guia = carregarComAcesso(idGlosa, emailUsuario);
                BigDecimal bruto = guia.getValorTotal() != null ? guia.getValorTotal() : BigDecimal.ZERO;

                guia.setStatus(StatusGuiaFaturamento.GLOSADA);
                guia.setValorPago(BigDecimal.ZERO);
                guia.setValorImpostoRetido(BigDecimal.ZERO);
                guia.setValorGlosado(bruto);
                if (guia.getMotivoGlosa() == null || guia.getMotivoGlosa().isBlank()) {
                    guia.setMotivoGlosa(motivoPadrao);
                }
                atualizadas.add(guia);
            }
        }

        guiaRepository.saveAll(atualizadas);
        return atualizadas.stream().map(GuiaFaturamentoDTO::create).toList();
    }

    private AnaliseConciliacaoDTO executarAnalise(
            List<GuiaFaturamentoConvenio> guias,
            BigDecimal valorRecebido,
            BigDecimal percentualRetencao,
            BigDecimal tolerancia,
            String tipo,
            String titulo
    ) {
        long alvoCentavos = paraCentavos(valorRecebido);
        long tolCentavos = paraCentavos(tolerancia);

        List<NotaCandidata> notas = new ArrayList<>();
        long somaTodasAlvo = 0L;
        BigDecimal totalImpostoTodas = BigDecimal.ZERO;
        BigDecimal totalLiquidoTodas = BigDecimal.ZERO;

        for (GuiaFaturamentoConvenio g : guias) {
            BigDecimal bruto = g.getValorTotal() != null ? g.getValorTotal() : BigDecimal.ZERO;
            BigDecimal imposto = calcularImposto(bruto, percentualRetencao);
            BigDecimal liquido = bruto.subtract(imposto).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            long valorComparacao = "LIQUIDO".equals(tipo) ? paraCentavos(liquido) : paraCentavos(bruto);
            somaTodasAlvo += valorComparacao;
            totalImpostoTodas = totalImpostoTodas.add(imposto);
            totalLiquidoTodas = totalLiquidoTodas.add(liquido);
            notas.add(new NotaCandidata(g, bruto, imposto, liquido, valorComparacao));
        }

        // Ordena por valor descendente para acelerar a poda no branch-and-bound
        notas.sort(Comparator.comparingLong(NotaCandidata::valorComparacao).reversed());

        // 1. Checagem rápida: 100% das notas pagas batem com o depósito?
        boolean todasBatem = Math.abs(somaTodasAlvo - alvoCentavos) <= tolCentavos;
        boolean semGlosaApenasImposto = "LIQUIDO".equals(tipo) && todasBatem && percentualRetencao.compareTo(BigDecimal.ZERO) > 0;

        // 2. Busca por combinações (Subset Sum com poda)
        SearchContext ctx = new SearchContext(notas, alvoCentavos, tolCentavos);
        ctx.buscar();

        List<CenarioConciliacaoDTO> cenarios = new ArrayList<>();
        boolean matchExato = !ctx.exatos.isEmpty();

        List<List<Integer>> escolhidos;
        if (matchExato) {
            // Prioriza cenários com MENOS notas glosadas (mais notas pagas)
            ctx.exatos.sort(Comparator
                    .comparingInt((List<Integer> idxs) -> notas.size() - idxs.size())
                    .thenComparingLong(idxs -> Math.abs(somarIndices(notas, idxs) - alvoCentavos)));
            escolhidos = ctx.exatos.stream().limit(MAX_CENARIOS_RETORNADOS).toList();
        } else {
            escolhidos = ctx.melhorAproximacao != null ? List.of(ctx.melhorAproximacao) : List.of();
        }

        int idxCenario = 1;
        for (List<Integer> pagosIdx : escolhidos) {
            Set<Integer> pagosSet = new HashSet<>(pagosIdx);
            List<GuiaResumoConciliacaoDTO> pagas = new ArrayList<>();
            List<GuiaResumoConciliacaoDTO> glosadas = new ArrayList<>();
            BigDecimal somaBrutoPagas = BigDecimal.ZERO;
            BigDecimal somaImpostoPagas = BigDecimal.ZERO;
            BigDecimal somaLiquidoPagas = BigDecimal.ZERO;
            BigDecimal somaBrutoGlosadas = BigDecimal.ZERO;

            for (int i = 0; i < notas.size(); i++) {
                NotaCandidata n = notas.get(i);
                GuiaResumoConciliacaoDTO resumo = toResumo(n);
                if (pagosSet.contains(i)) {
                    pagas.add(resumo);
                    somaBrutoPagas = somaBrutoPagas.add(n.bruto);
                    somaImpostoPagas = somaImpostoPagas.add(n.imposto);
                    somaLiquidoPagas = somaLiquidoPagas.add(n.liquido);
                } else {
                    glosadas.add(resumo);
                    somaBrutoGlosadas = somaBrutoGlosadas.add(n.bruto);
                }
            }

            BigDecimal esperado = "LIQUIDO".equals(tipo) ? somaLiquidoPagas : somaBrutoPagas;
            BigDecimal residual = valorRecebido.subtract(esperado).setScale(2, RoundingMode.HALF_UP);
            boolean isExato = Math.abs(paraCentavos(residual)) <= tolCentavos;

            List<SugestaoGlosaParcialDTO> sugestoesParciais = isExato
                    ? List.of()
                    : sugerirGlosasParciais(guias, residual.abs(), percentualRetencao, tipo, tolerancia);

            cenarios.add(CenarioConciliacaoDTO.builder()
                    .indice(idxCenario++)
                    .exato(isExato)
                    .somaNotasPagasBruto(somaBrutoPagas.setScale(2, RoundingMode.HALF_UP))
                    .somaImpostoRetido(somaImpostoPagas.setScale(2, RoundingMode.HALF_UP))
                    .somaNotasPagasLiquido(somaLiquidoPagas.setScale(2, RoundingMode.HALF_UP))
                    .somaNotasGlosadasBruto(somaBrutoGlosadas.setScale(2, RoundingMode.HALF_UP))
                    .diferencaResidual(residual)
                    .guiasPagas(pagas)
                    .guiasGlosadas(glosadas)
                    .sugestoesGlosaParcial(sugestoesParciais)
                    .build());
        }

        String diagnostico;
        if (semGlosaApenasImposto) {
            diagnostico = "Nenhuma nota glosada! A diferença corresponde exatamente à retenção de "
                    + percentualRetencao.stripTrailingZeros().toPlainString() + "% de impostos sobre todas as "
                    + guias.size() + " nota(s).";
        } else if (matchExato && todasBatem) {
            diagnostico = "Pagamento integral confirmado! Todas as " + guias.size() + " nota(s) foram pagas sem glosa.";
        } else if (matchExato) {
            CenarioConciliacaoDTO primeiro = cenarios.get(0);
            diagnostico = cenarios.size() == 1
                    ? "Combinação única encontrada: " + primeiro.getGuiasPagas().size() + " nota(s) paga(s) e "
                    + primeiro.getGuiasGlosadas().size() + " nota(s) glosada(s)."
                    : cenarios.size() + " combinações possíveis encontradas (empate de valores). Revise qual faz sentido antes de confirmar.";
        } else {
            diagnostico = "Nenhuma combinação exata de notas inteiras fechou o depósito. Veja abaixo a aproximação mais próxima e possíveis glosas parciais por sessão.";
        }

        return AnaliseConciliacaoDTO.builder()
                .tipo(tipo)
                .titulo(titulo)
                .resumoDiagnostico(diagnostico)
                .semGlosaApenasImposto(semGlosaApenasImposto)
                .matchExato(matchExato)
                .totalImpostoEstimadoSobreTodas(totalImpostoTodas.setScale(2, RoundingMode.HALF_UP))
                .totalLiquidoEsperadoSobreTodas(totalLiquidoTodas.setScale(2, RoundingMode.HALF_UP))
                .cenarios(cenarios)
                .build();
    }

    private List<SugestaoGlosaParcialDTO> sugerirGlosasParciais(
            List<GuiaFaturamentoConvenio> guias,
            BigDecimal diferencaAbs,
            BigDecimal percentualRetencao,
            String tipo,
            BigDecimal tolerancia
    ) {
        if (diferencaAbs.compareTo(BigDecimal.ZERO) <= 0) return List.of();

        long diffCentavos = paraCentavos(diferencaAbs);
        long tolCentavos = Math.max(paraCentavos(tolerancia), 10L); // até R$ 0,10 de arredondamento por sessão

        Map<String, BigDecimal> precosPorEspecialidade = new LinkedHashMap<>();
        for (GuiaFaturamentoConvenio g : guias) {
            if (g.getItens() == null) continue;
            for (GuiaFaturamentoItem item : g.getItens()) {
                if (item.getValorUnitarioConvenio() == null || item.getValorUnitarioConvenio().compareTo(BigDecimal.ZERO) <= 0) {
                    continue;
                }
                String esp = item.getTipoCompromissoNome() != null ? item.getTipoCompromissoNome() : "Sessão";
                BigDecimal unitario = "LIQUIDO".equals(tipo)
                        ? item.getValorUnitarioConvenio().subtract(calcularImposto(item.getValorUnitarioConvenio(), percentualRetencao))
                        : item.getValorUnitarioConvenio();
                precosPorEspecialidade.putIfAbsent(esp + "|" + unitario.setScale(2, RoundingMode.HALF_UP), unitario.setScale(2, RoundingMode.HALF_UP));
            }
        }

        List<SugestaoGlosaParcialDTO> sugestoes = new ArrayList<>();
        for (Map.Entry<String, BigDecimal> entry : precosPorEspecialidade.entrySet()) {
            String esp = entry.getKey().split("\\|")[0];
            BigDecimal unit = entry.getValue();
            long unitCent = paraCentavos(unit);
            if (unitCent <= 0) continue;

            for (int qtd = 1; qtd <= 10; qtd++) {
                long totalEst = unitCent * qtd;
                if (Math.abs(totalEst - diffCentavos) <= tolCentavos) {
                    BigDecimal totalBig = BigDecimal.valueOf(totalEst, 2);
                    sugestoes.add(SugestaoGlosaParcialDTO.builder()
                            .especialidade(esp)
                            .valorUnitario(unit)
                            .quantidadeSessoesEstimada(qtd)
                            .valorTotalEstimado(totalBig)
                            .descricao("A diferença equivale a " + qtd + " sessão(ões) de " + esp + " (R$ " + unit + " cada)")
                            .build());
                    break;
                }
            }
        }
        return sugestoes.stream().limit(4).toList();
    }

    private GuiaResumoConciliacaoDTO toResumo(NotaCandidata n) {
        GuiaFaturamentoConvenio g = n.guia;
        String nomePac = (g.getPaciente() != null && g.getPaciente().getPessoaPaciente() != null)
                ? g.getPaciente().getPessoaPaciente().getNomePessoa()
                : (g.getPaciente() != null ? g.getPaciente().getApelidoPaciente() : "Paciente");

        List<GuiaFaturamentoItem> itensAtivos = g.getItens() == null
                ? List.of()
                : g.getItens().stream().filter(i -> i.getAtivo() == null || i.getAtivo()).toList();

        Map<String, Long> contagemPorEsp = itensAtivos.stream()
                .collect(Collectors.groupingBy(
                        i -> i.getTipoCompromissoNome() != null ? i.getTipoCompromissoNome() : "Atendimento",
                        LinkedHashMap::new,
                        Collectors.counting()
                ));

        String resumoEsp = contagemPorEsp.entrySet().stream()
                .map(e -> e.getValue() + "x " + e.getKey())
                .collect(Collectors.joining(", "));

        return GuiaResumoConciliacaoDTO.builder()
                .idGuiaFaturamento(g.getIdGuiaFaturamento())
                .numeroLoteGuia(g.getNumeroLoteGuia())
                .nomePaciente(nomePac)
                .valorBruto(n.bruto.setScale(2, RoundingMode.HALF_UP))
                .valorImpostoEstimado(n.imposto.setScale(2, RoundingMode.HALF_UP))
                .valorLiquidoEstimado(n.liquido.setScale(2, RoundingMode.HALF_UP))
                .quantidadeSessoes(itensAtivos.size())
                .resumoEspecialidades(resumoEsp)
                .build();
    }

    private List<GuiaFaturamentoConvenio> resolverGuiasBordero(
            SimularConciliacaoBorderoDTO dto,
            String emailUsuario
    ) {
        if (dto.getIdsGuias() != null && !dto.getIdsGuias().isEmpty()) {
            List<GuiaFaturamentoConvenio> lista = new ArrayList<>();
            for (String id : dto.getIdsGuias()) {
                lista.add(carregarComAcesso(id, emailUsuario));
            }
            return lista;
        }

        List<GuiaFaturamentoConvenio> base = faturamentoConvenioService.listarGuias(
                dto.getIdClinica(), null, emailUsuario);

        return base.stream()
                .filter(g -> g.getStatus() == StatusGuiaFaturamento.ENVIADA_CONVENIO
                        || g.getStatus() == StatusGuiaFaturamento.GLOSADA
                        || g.getStatus() == StatusGuiaFaturamento.PAGA_PARCIALMENTE
                        || g.getStatus() == StatusGuiaFaturamento.EM_RECURSO_GLOSA)
                .filter(g -> dto.getIdPlanoSaude() == null || dto.getIdPlanoSaude().isBlank()
                        || (g.getPlanoSaude() != null && dto.getIdPlanoSaude().equals(g.getPlanoSaude().getIdPlanoSaude())))
                .filter(g -> dto.getProtocoloLoteEnvio() == null || dto.getProtocoloLoteEnvio().isBlank()
                        || dto.getProtocoloLoteEnvio().equals(g.getProtocoloLoteEnvio()))
                .filter(g -> dto.getDataEnvioConvenio() == null
                        || dto.getDataEnvioConvenio().equals(g.getDataEnvioConvenio()))
                .toList();
    }

    private BigDecimal resolverPercentualRetencao(
            SimularConciliacaoBorderoDTO dto,
            List<GuiaFaturamentoConvenio> guias
    ) {
        if (dto.getPercentualRetencao() != null && dto.getPercentualRetencao().compareTo(BigDecimal.ZERO) > 0) {
            return dto.getPercentualRetencao().setScale(2, RoundingMode.HALF_UP);
        }
        GuiaFaturamentoConvenio ref = guias.get(0);
        if (ref.getClinica() != null && ref.getPlanoSaude() != null) {
            Optional<BigDecimal> padrao = clinicaPlanoSaudeRepository
                    .findByClinicaIdClinicaAndPlanoSaudeIdPlanoSaude(
                            ref.getClinica().getIdClinica(),
                            ref.getPlanoSaude().getIdPlanoSaude())
                    .map(ClinicaPlanoSaude::getPercentualRetencaoPadrao)
                    .filter(v -> v != null && v.compareTo(BigDecimal.ZERO) > 0);
            if (padrao.isPresent()) {
                return padrao.get().setScale(2, RoundingMode.HALF_UP);
            }
        }
        return RETENCAO_PADRAO_FALLBACK;
    }

    private GuiaFaturamentoConvenio carregarComAcesso(String idGuia, String emailUsuario) {
        GuiaFaturamentoConvenio guia = guiaRepository.findById(idGuia)
                .orElseThrow(() -> new IllegalArgumentException("Guia não encontrada: " + idGuia));
        clinicaAccessHelper.validarEAcessarClinica(
                guia.getClinica() != null ? guia.getClinica().getIdClinica() : null,
                emailUsuario
        );
        return guia;
    }

    private static BigDecimal calcularImposto(BigDecimal bruto, BigDecimal percentual) {
        if (bruto == null || percentual == null || percentual.compareTo(BigDecimal.ZERO) <= 0) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        return bruto.multiply(percentual).divide(CEM, 2, RoundingMode.HALF_UP);
    }

    private static long paraCentavos(BigDecimal valor) {
        return valor.multiply(CEM).setScale(0, RoundingMode.HALF_UP).longValue();
    }

    private static long somarIndices(List<NotaCandidata> notas, List<Integer> idxs) {
        long s = 0;
        for (int i : idxs) s += notas.get(i).valorComparacao;
        return s;
    }

    private record NotaCandidata(
            GuiaFaturamentoConvenio guia,
            BigDecimal bruto,
            BigDecimal imposto,
            BigDecimal liquido,
            long valorComparacao
    ) {}

    private static final class SearchContext {
        private final List<NotaCandidata> notas;
        private final long alvo;
        private final long tol;
        private final long[] somaRestante;
        private final List<List<Integer>> exatos = new ArrayList<>();
        private List<Integer> melhorAproximacao = null;
        private long menorDistancia = Long.MAX_VALUE;
        private int nosVisitados = 0;

        SearchContext(List<NotaCandidata> notas, long alvo, long tol) {
            this.notas = notas;
            this.alvo = alvo;
            this.tol = tol;
            this.somaRestante = new long[notas.size() + 1];
            for (int i = notas.size() - 1; i >= 0; i--) {
                somaRestante[i] = somaRestante[i + 1] + notas.get(i).valorComparacao;
            }
        }

        void buscar() {
            dfs(0, 0L, new ArrayList<>());
        }

        private void dfs(int idx, long somaAtual, List<Integer> atual) {
            if (++nosVisitados > MAX_NOS_BUSCA || exatos.size() >= MAX_CANDIDATOS_BUSCA) {
                return;
            }

            long dist = Math.abs(somaAtual - alvo);
            if (!atual.isEmpty() && dist < menorDistancia) {
                menorDistancia = dist;
                melhorAproximacao = new ArrayList<>(atual);
            }

            if (!atual.isEmpty() && dist <= tol) {
                exatos.add(new ArrayList<>(atual));
                // Continua apenas se ainda houver outros ramos (não adiciona mais itens positivos se já passou do alvo)
                if (somaAtual >= alvo) {
                    return;
                }
            }

            if (idx >= notas.size()) {
                return;
            }

            // Poda superior: se mesmo sem adicionar nada já passou demais do alvo (e já temos algo próximo)
            if (somaAtual > alvo + tol && !exatos.isEmpty()) {
                return;
            }
            // Poda inferior: se somar tudo que resta ainda não chega perto do melhor já encontrado
            if (!exatos.isEmpty() && somaAtual + somaRestante[idx] < alvo - tol) {
                return;
            }
            if (exatos.isEmpty() && menorDistancia < Long.MAX_VALUE
                    && (alvo - (somaAtual + somaRestante[idx])) > menorDistancia) {
                return;
            }

            // Ramo 1: incluir nota idx
            atual.add(idx);
            dfs(idx + 1, somaAtual + notas.get(idx).valorComparacao, atual);
            atual.remove(atual.size() - 1);

            // Ramo 2: não incluir nota idx
            dfs(idx + 1, somaAtual, atual);
        }
    }
}
