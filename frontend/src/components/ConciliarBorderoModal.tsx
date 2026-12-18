import { useState, useEffect, type FormEvent } from 'react';
import {
  X,
  Scale,
  Search,
  CheckCircle2,
  AlertTriangle,
  Sparkles,
  Loader2,
  Percent,
  Receipt,
} from 'lucide-react';
import { financeiroService } from '../services/financeiroService';
import type {
  AnaliseConciliacao,
  CenarioConciliacao,
  GuiaFaturamento,
  ResultadoConciliacaoBordero,
} from '../types/financeiro';

export interface BorderoParaConciliar {
  chave: string;
  protocolo?: string | null;
  idPlanoSaude: string;
  nomePlano: string;
  dataEnvio?: string | null;
  guias: GuiaFaturamento[];
  totalEnviado: number;
  percentualRetencaoPadrao?: number | null;
}

interface ConciliarBorderoModalProps {
  bordero: BorderoParaConciliar | null;
  clinicaId?: string;
  onClose: () => void;
  onConfirmed: (msg: string) => void;
}

const PRESETS_RETENCAO = [
  { label: '1,5% (IRRF)', valor: '1.50' },
  { label: '4,65% (CSRF)', valor: '4.65' },
  { label: '6,15% (IRRF+CSRF)', valor: '6.15' },
  { label: '8,15% (+2% ISS)', valor: '8.15' },
  { label: '11,15% (+5% ISS)', valor: '11.15' },
];

const formatBRL = (v?: number | null) =>
  (v ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });

export default function ConciliarBorderoModal({
  bordero,
  clinicaId,
  onClose,
  onConfirmed,
}: ConciliarBorderoModalProps) {
  const [valorRecebido, setValorRecebido] = useState('');
  const [percentualRetencao, setPercentualRetencao] = useState('6.15');
  const [tolerancia, setTolerancia] = useState('0.05');
  const [dataPagamento, setDataPagamento] = useState(() => new Date().toISOString().slice(0, 10));
  const [simulating, setSimulating] = useState(false);
  const [confirmingKey, setConfirmingKey] = useState<string | null>(null);
  const [erro, setErro] = useState('');
  const [resultado, setResultado] = useState<ResultadoConciliacaoBordero | null>(null);

  useEffect(() => {
    if (bordero) {
      setValorRecebido('');
      setPercentualRetencao(
        bordero.percentualRetencaoPadrao != null && bordero.percentualRetencaoPadrao > 0
          ? String(bordero.percentualRetencaoPadrao)
          : '6.15'
      );
      setTolerancia('0.05');
      setResultado(null);
      setErro('');
    }
  }, [bordero]);

  if (!bordero) return null;

  const guiasAlvo = bordero.guias.filter((g) => g.status !== 'PAGA' && g.status !== 'CANCELADA');
  const guiasParaAnalise = guiasAlvo.length > 0 ? guiasAlvo : bordero.guias;
  const totalAlvo = guiasParaAnalise.reduce((acc, g) => acc + (g.valorTotal || 0), 0);

  const handleSimular = async (e: FormEvent) => {
    e.preventDefault();
    const valorNum = Number(valorRecebido.replace(',', '.'));
    if (!valorNum || valorNum <= 0) {
      setErro('Informe o valor depositado pelo convênio.');
      return;
    }

    setSimulating(true);
    setErro('');
    try {
      const res = await financeiroService.simularConciliacaoBordero({
        idClinica: clinicaId || undefined,
        idPlanoSaude: bordero.idPlanoSaude,
        protocoloLoteEnvio: bordero.protocolo || undefined,
        idsGuias: guiasParaAnalise.map((g) => g.idGuiaFaturamento),
        valorRecebido: valorNum,
        percentualRetencao: percentualRetencao ? Number(percentualRetencao.replace(',', '.')) : undefined,
        tolerancia: tolerancia !== '' ? Number(tolerancia.replace(',', '.')) : 0.05,
      });
      setResultado(res);
    } catch (err: any) {
      setErro(err?.response?.data?.message || err?.message || 'Erro ao simular conciliação.');
    } finally {
      setSimulating(false);
    }
  };

  const handleConfirmarCenario = async (analise: AnaliseConciliacao, cenario: CenarioConciliacao) => {
    const isLiquido = analise.tipo === 'LIQUIDO';
    const resumoMsg = `Confirmar conciliação (${isLiquido ? `Líquido c/ ${resultado?.percentualRetencaoUtilizado}% de impostos` : 'Valor Bruto'})?\n\n` +
      `• ${cenario.guiasPagas.length} guia(s) serão marcadas como PAGA\n` +
      `• ${cenario.guiasGlosadas.length} guia(s) serão marcadas como GLOSADA`;
    if (!window.confirm(resumoMsg)) return;

    const key = `${analise.tipo}-${cenario.indice}`;
    setConfirmingKey(key);
    setErro('');
    try {
      await financeiroService.confirmarConciliacaoBordero({
        idsGuiasPagas: cenario.guiasPagas.map((g) => g.idGuiaFaturamento),
        idsGuiasGlosadas: cenario.guiasGlosadas.map((g) => g.idGuiaFaturamento),
        aplicarRetencaoImposto: isLiquido,
        percentualRetencao: isLiquido ? resultado?.percentualRetencaoUtilizado : 0,
        dataPagamento,
        motivoGlosaPadrao: 'Glosa identificada via conciliação por totalização do borderô',
      });
      onConfirmed(
        `Conciliação confirmada! ${cenario.guiasPagas.length} guia(s) baixada(s) como Paga e ${cenario.guiasGlosadas.length} marcada(s) como Glosada.`
      );
      onClose();
    } catch (err: any) {
      setErro(err?.response?.data?.message || err?.message || 'Erro ao confirmar conciliação.');
    } finally {
      setConfirmingKey(null);
    }
  };

  const renderColunaAnalise = (analise: AnaliseConciliacao) => {
    const isLiquido = analise.tipo === 'LIQUIDO';
    const borderClass = analise.semGlosaApenasImposto
      ? 'border-emerald-400 bg-emerald-50/40'
      : analise.matchExato
      ? 'border-indigo-300 bg-indigo-50/20'
      : 'border-amber-300 bg-amber-50/20';

    return (
      <div className={`rounded-2xl border-2 p-4 space-y-3 ${borderClass}`}>
        <div className="flex items-start justify-between gap-2">
          <div>
            <div className="flex items-center gap-1.5">
              {isLiquido ? (
                <Percent className="h-4 w-4 text-purple-600" />
              ) : (
                <Receipt className="h-4 w-4 text-indigo-600" />
              )}
              <h4 className="text-sm font-bold text-gray-900">{analise.titulo}</h4>
            </div>
            <p className="text-xs text-gray-600 mt-1">{analise.resumoDiagnostico}</p>
          </div>

          <span
            className={`px-2.5 py-1 rounded-full text-[11px] font-bold shrink-0 ${
              analise.semGlosaApenasImposto
                ? 'bg-emerald-100 text-emerald-800'
                : analise.matchExato
                ? 'bg-indigo-100 text-indigo-800'
                : 'bg-amber-100 text-amber-800'
            }`}
          >
            {analise.semGlosaApenasImposto
              ? 'Zero Glosa (Só Imposto)'
              : analise.matchExato
              ? 'Match Exato'
              : 'Aproximação'}
          </span>
        </div>

        {isLiquido && (
          <div className="grid grid-cols-2 gap-2 text-[11px] bg-white/80 rounded-xl p-2.5 border border-gray-200">
            <div>
              <span className="text-gray-500 block">Imposto estimado (100% notas)</span>
              <strong className="text-amber-700">{formatBRL(analise.totalImpostoEstimadoSobreTodas)}</strong>
            </div>
            <div>
              <span className="text-gray-500 block">Líquido esperado (100% notas)</span>
              <strong className="text-gray-900">{formatBRL(analise.totalLiquidoEsperadoSobreTodas)}</strong>
            </div>
          </div>
        )}

        <div className="space-y-3">
          {analise.cenarios.map((cen) => {
            const key = `${analise.tipo}-${cen.indice}`;
            const isBusy = confirmingKey === key;
            return (
              <div key={key} className="bg-white rounded-xl border border-gray-200 p-3.5 space-y-3 shadow-xs">
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-gray-100 pb-2">
                  <div className="flex items-center gap-2">
                    <span className="text-xs font-bold text-gray-800">Cenário #{cen.indice}</span>
                    {cen.exato ? (
                      <span className="px-2 py-0.5 rounded-md bg-emerald-50 text-emerald-700 text-[10px] font-bold">
                        Fecha exato
                      </span>
                    ) : (
                      <span className="px-2 py-0.5 rounded-md bg-amber-50 text-amber-700 text-[10px] font-bold">
                        Diferença residual: {formatBRL(cen.diferencaResidual)}
                      </span>
                    )}
                  </div>
                  <div className="text-right text-[11px] text-gray-600">
                    <span>
                      Pagas: <strong className="text-emerald-700">{formatBRL(isLiquido ? cen.somaNotasPagasLiquido : cen.somaNotasPagasBruto)}</strong>
                    </span>
                    {isLiquido && cen.somaImpostoRetido > 0 && (
                      <span className="ml-2 text-amber-700">Imposto: {formatBRL(cen.somaImpostoRetido)}</span>
                    )}
                    {cen.somaNotasGlosadasBruto > 0 && (
                      <span className="ml-2 text-rose-700 font-semibold">
                        Glosa: {formatBRL(cen.somaNotasGlosadasBruto)}
                      </span>
                    )}
                  </div>
                </div>

                {/* Notas Pagas */}
                <div>
                  <span className="text-[11px] font-bold text-emerald-700 uppercase tracking-wider block mb-1">
                    Notas Pagas ({cen.guiasPagas.length})
                  </span>
                  <div className="space-y-1 max-h-40 overflow-y-auto">
                    {cen.guiasPagas.map((g) => (
                      <div
                        key={g.idGuiaFaturamento}
                        className="flex items-center justify-between gap-2 text-xs bg-emerald-50/50 border border-emerald-100 rounded-lg px-2.5 py-1.5"
                      >
                        <div className="min-w-0">
                          <span className="font-semibold text-gray-900">{g.nomePaciente}</span>
                          <span className="text-[10px] text-gray-500 ml-1.5">({g.numeroLoteGuia})</span>
                          {g.resumoEspecialidades && (
                            <span className="block text-[10px] text-gray-500 truncate">{g.resumoEspecialidades}</span>
                          )}
                        </div>
                        <div className="text-right shrink-0">
                          <span className="font-bold text-emerald-800 block">
                            {formatBRL(isLiquido ? g.valorLiquidoEstimado : g.valorBruto)}
                          </span>
                          {isLiquido && (
                            <span className="text-[10px] text-gray-400">Bruto: {formatBRL(g.valorBruto)}</span>
                          )}
                        </div>
                      </div>
                    ))}
                  </div>
                </div>

                {/* Notas Glosadas */}
                {cen.guiasGlosadas.length > 0 && (
                  <div>
                    <span className="text-[11px] font-bold text-rose-700 uppercase tracking-wider block mb-1">
                      Possíveis Notas Glosadas ({cen.guiasGlosadas.length})
                    </span>
                    <div className="space-y-1 max-h-36 overflow-y-auto">
                      {cen.guiasGlosadas.map((g) => (
                        <div
                          key={g.idGuiaFaturamento}
                          className="flex items-center justify-between gap-2 text-xs bg-rose-50/70 border border-rose-200 rounded-lg px-2.5 py-1.5"
                        >
                          <div className="min-w-0">
                            <span className="font-semibold text-rose-900">{g.nomePaciente}</span>
                            <span className="text-[10px] text-rose-600 ml-1.5">({g.numeroLoteGuia})</span>
                            {g.resumoEspecialidades && (
                              <span className="block text-[10px] text-rose-700/80 truncate">{g.resumoEspecialidades}</span>
                            )}
                          </div>
                          <span className="font-bold text-rose-700 shrink-0">{formatBRL(g.valorBruto)}</span>
                        </div>
                      ))}
                    </div>
                  </div>
                )}

                {/* Sugestões de Glosa Parcial */}
                {cen.sugestoesGlosaParcial.length > 0 && (
                  <div className="p-2.5 rounded-lg bg-amber-50 border border-amber-200 space-y-1">
                    <span className="text-[11px] font-bold text-amber-800 flex items-center gap-1">
                      <Sparkles className="h-3.5 w-3.5" /> Possível glosa parcial por sessão:
                    </span>
                    {cen.sugestoesGlosaParcial.map((s, idx) => (
                      <p key={idx} className="text-[11px] text-amber-900">
                        • {s.descricao}
                      </p>
                    ))}
                  </div>
                )}

                <div className="flex justify-end pt-1">
                  <button
                    type="button"
                    disabled={Boolean(confirmingKey)}
                    onClick={() => handleConfirmarCenario(analise, cen)}
                    className={`px-3.5 py-1.5 text-xs font-semibold text-white rounded-lg flex items-center gap-1.5 disabled:opacity-50 ${
                      isLiquido
                        ? 'bg-purple-600 hover:bg-purple-700'
                        : 'bg-indigo-600 hover:bg-indigo-700'
                    }`}
                  >
                    {isBusy ? (
                      <Loader2 className="h-3.5 w-3.5 animate-spin" />
                    ) : (
                      <CheckCircle2 className="h-3.5 w-3.5" />
                    )}
                    Confirmar Este Cenário
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    );
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl max-w-6xl w-full max-h-[92vh] flex flex-col shadow-2xl border border-gray-200 overflow-hidden">
        {/* Topo */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-indigo-100 text-indigo-700 rounded-xl">
              <Scale className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-gray-900">
                Conciliar Borderô & Rastrear Glosas — {bordero.nomePlano}
              </h3>
              <p className="text-xs text-gray-500">
                {bordero.protocolo ? `Protocolo ${bordero.protocolo} · ` : ''}
                {guiasParaAnalise.length} nota(s) em análise · Total Bruto: <strong>{formatBRL(totalAlvo)}</strong>
              </p>
            </div>
          </div>
          <button onClick={onClose} className="p-1.5 text-gray-400 hover:text-gray-600 rounded-lg">
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Corpo */}
        <div className="p-6 overflow-y-auto flex-1 space-y-5">
          {erro && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-xs text-red-700 flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0" />
              <span>{erro}</span>
            </div>
          )}

          {/* Formulário de Entrada */}
          <form onSubmit={handleSimular} className="bg-gray-50 border border-gray-200 rounded-2xl p-4 space-y-3">
            <div className="grid grid-cols-1 md:grid-cols-5 gap-3">
              <div className="md:col-span-2">
                <label className="block text-[11px] font-semibold text-gray-700 mb-1">
                  Valor Depositado pelo Convênio (R$) *
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0.01"
                  required
                  placeholder={`Ex: ${totalAlvo.toFixed(2)}`}
                  value={valorRecebido}
                  onChange={(e) => setValorRecebido(e.target.value)}
                  className="w-full px-3 py-2 text-sm font-semibold border border-gray-300 rounded-xl bg-white focus:ring-2 focus:ring-indigo-500"
                />
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-gray-700 mb-1">
                  Retenção Impostos (%)
                </label>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  max="50"
                  value={percentualRetencao}
                  onChange={(e) => setPercentualRetencao(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-gray-300 rounded-xl bg-white"
                />
              </div>

              <div>
                <label className="block text-[11px] font-semibold text-gray-700 mb-1">
                  Data do Depósito
                </label>
                <input
                  type="date"
                  value={dataPagamento}
                  onChange={(e) => setDataPagamento(e.target.value)}
                  className="w-full px-3 py-2 text-sm border border-gray-300 rounded-xl bg-white"
                />
              </div>

              <div className="flex items-end">
                <button
                  type="submit"
                  disabled={simulating}
                  className="w-full px-4 py-2 text-sm font-semibold text-white bg-indigo-600 hover:bg-indigo-700 rounded-xl flex items-center justify-center gap-1.5 disabled:opacity-50"
                >
                  {simulating ? <Loader2 className="h-4 w-4 animate-spin" /> : <Search className="h-4 w-4" />}
                  Rastrear Notas
                </button>
              </div>
            </div>

            {/* Atalhos rápidos de retenção tributária */}
            <div className="flex flex-wrap items-center gap-1.5 pt-1">
              <span className="text-[11px] text-gray-500 font-medium mr-1">Alíquotas comuns:</span>
              {PRESETS_RETENCAO.map((p) => (
                <button
                  key={p.valor}
                  type="button"
                  onClick={() => setPercentualRetencao(p.valor)}
                  className={`px-2.5 py-1 rounded-lg text-[11px] font-medium border transition ${
                    percentualRetencao === p.valor
                      ? 'bg-purple-600 text-white border-purple-600'
                      : 'bg-white text-gray-700 border-gray-200 hover:bg-purple-50'
                  }`}
                >
                  {p.label}
                </button>
              ))}
              <div className="ml-auto flex items-center gap-1.5">
                <span className="text-[11px] text-gray-500">Tolerância (R$):</span>
                <input
                  type="number"
                  step="0.01"
                  min="0"
                  max="5"
                  value={tolerancia}
                  onChange={(e) => setTolerancia(e.target.value)}
                  className="w-16 px-2 py-1 text-xs border border-gray-200 rounded-lg bg-white"
                />
              </div>
            </div>
          </form>

          {/* Comparativo lado a lado */}
          {resultado && (
            <div className="space-y-4">
              <div className="grid grid-cols-1 md:grid-cols-3 gap-3 bg-indigo-50/40 border border-indigo-100 rounded-xl p-3.5 text-xs">
                <div>
                  <span className="text-gray-500 block">Total Bruto Enviado ({resultado.quantidadeGuiasAnalisadas} notas)</span>
                  <strong className="text-base text-gray-900">{formatBRL(resultado.valorTotalBrutoEnviado)}</strong>
                </div>
                <div>
                  <span className="text-gray-500 block">Valor Depositado</span>
                  <strong className="text-base text-emerald-700">{formatBRL(resultado.valorRecebido)}</strong>
                </div>
                <div>
                  <span className="text-gray-500 block">Diferença Bruta</span>
                  <strong className="text-base text-rose-700">{formatBRL(resultado.diferencaBruta)}</strong>
                </div>
              </div>

              <div className="grid grid-cols-1 lg:grid-cols-2 gap-4">
                {renderColunaAnalise(resultado.visaoBruta)}
                {renderColunaAnalise(resultado.visaoLiquida)}
              </div>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
