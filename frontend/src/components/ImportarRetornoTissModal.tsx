import { useState, type ChangeEvent } from 'react';
import {
  X,
  FileCode2,
  Upload,
  CheckCircle2,
  AlertTriangle,
  Loader2,
  Link2,
  Link2Off,
} from 'lucide-react';
import { financeiroService } from '../services/financeiroService';
import type { ResultadoImportacaoTiss } from '../types/financeiro';

interface ImportarRetornoTissModalProps {
  isOpen: boolean;
  clinicaId?: string;
  onClose: () => void;
  onImported: (msg: string) => void;
}

const formatBRL = (v?: number | null) =>
  (v ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });

export default function ImportarRetornoTissModal({
  isOpen,
  clinicaId,
  onClose,
  onImported,
}: ImportarRetornoTissModalProps) {
  const [loading, setLoading] = useState(false);
  const [confirming, setConfirming] = useState(false);
  const [erro, setErro] = useState('');
  const [preview, setPreview] = useState<ResultadoImportacaoTiss | null>(null);
  const [dataPagamento, setDataPagamento] = useState(() => new Date().toISOString().slice(0, 10));

  if (!isOpen) return null;

  const handleFileChange = async (e: ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setLoading(true);
    setErro('');
    setPreview(null);
    try {
      const res = await financeiroService.simularImportacaoTiss(file, clinicaId);
      setPreview(res);
      if (res.dataPagamento) {
        setDataPagamento(res.dataPagamento);
      }
    } catch (err: any) {
      setErro(err?.response?.data?.message || err?.message || 'Não foi possível ler o arquivo XML TISS.');
    } finally {
      setLoading(false);
      e.target.value = '';
    }
  };

  const handleConfirmar = async () => {
    if (!preview) return;
    const casadas = preview.itens.filter((i) => i.casada && i.idGuiaFaturamento);
    if (casadas.length === 0) {
      setErro('Nenhuma guia do XML foi encontrada no sistema para aplicar.');
      return;
    }

    setConfirming(true);
    setErro('');
    try {
      await financeiroService.confirmarImportacaoTiss({
        dataPagamento,
        itens: casadas.map((i) => ({
          idGuiaFaturamento: i.idGuiaFaturamento!,
          status: i.statusSugerido,
          valorPago: i.valorLiberado,
          valorGlosado: i.valorGlosa,
          codigoGlosaAns: i.codigoGlosaAns || undefined,
          motivoGlosa: i.descricaoGlosaAns || undefined,
        })),
      });
      onImported(
        `Retorno TISS aplicado com sucesso! ${casadas.length} guia(s) atualizada(s) automaticamente.`
      );
      setPreview(null);
      onClose();
    } catch (err: any) {
      setErro(err?.response?.data?.message || err?.message || 'Erro ao aplicar o retorno TISS.');
    } finally {
      setConfirming(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 overflow-y-auto bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl max-w-5xl w-full max-h-[92vh] flex flex-col shadow-2xl border border-gray-200 overflow-hidden">
        {/* Header */}
        <div className="flex items-center justify-between px-6 py-4 border-b border-gray-200">
          <div className="flex items-center gap-2.5">
            <div className="p-2 bg-purple-100 text-purple-700 rounded-xl">
              <FileCode2 className="h-5 w-5" />
            </div>
            <div>
              <h3 className="text-base font-bold text-gray-900">Importar XML de Retorno TISS (ANS)</h3>
              <p className="text-xs text-gray-500">
                Suba o Demonstrativo de Análise de Conta / Pagamento (.xml) da UNIMED ou outro convênio.
              </p>
            </div>
          </div>
          <button onClick={onClose} className="p-1.5 text-gray-400 hover:text-gray-600 rounded-lg">
            <X className="h-5 w-5" />
          </button>
        </div>

        {/* Body */}
        <div className="p-6 overflow-y-auto flex-1 space-y-5">
          {erro && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-xs text-red-700 flex items-center gap-2">
              <AlertTriangle className="h-4 w-4 shrink-0" />
              <span>{erro}</span>
            </div>
          )}

          {/* Área de Upload */}
          <label className="flex flex-col items-center justify-center gap-2 p-6 border-2 border-dashed border-purple-300 bg-purple-50/30 hover:bg-purple-50/60 rounded-2xl cursor-pointer transition">
            {loading ? (
              <Loader2 className="h-7 w-7 text-purple-600 animate-spin" />
            ) : (
              <Upload className="h-7 w-7 text-purple-600" />
            )}
            <span className="text-sm font-semibold text-purple-900">
              {loading ? 'Analisando XML TISS...' : 'Clique para selecionar o arquivo .xml de retorno do convênio'}
            </span>
            <span className="text-xs text-gray-500">
              Compatível com TISS 3.05, 4.00 e 4.01 (Demonstrativo de Análise de Conta / Glosas)
            </span>
            <input type="file" accept=".xml,text/xml,application/xml" onChange={handleFileChange} className="hidden" />
          </label>

          {/* Preview */}
          {preview && (
            <div className="space-y-4">
              <div className="grid grid-cols-2 md:grid-cols-4 gap-3 bg-gray-50 border border-gray-200 rounded-xl p-4 text-xs">
                <div>
                  <span className="text-gray-500 block">Operadora / Versão</span>
                  <strong className="text-gray-900">
                    {preview.nomeOperadora || preview.registroAnsOperadora || 'Convênio'}
                  </strong>
                  {preview.versaoTiss && <span className="text-[10px] text-gray-400 block">TISS {preview.versaoTiss}</span>}
                </div>
                <div>
                  <span className="text-gray-500 block">Valor Informado</span>
                  <strong className="text-sm text-gray-900">{formatBRL(preview.valorTotalInformado)}</strong>
                </div>
                <div>
                  <span className="text-gray-500 block">Valor Liberado (Pago)</span>
                  <strong className="text-sm text-emerald-700">{formatBRL(preview.valorTotalLiberado)}</strong>
                </div>
                <div>
                  <span className="text-gray-500 block">Total Glosado</span>
                  <strong className="text-sm text-rose-700">{formatBRL(preview.valorTotalGlosado)}</strong>
                </div>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-3 text-xs">
                <div className="flex items-center gap-3">
                  <span className="px-2.5 py-1 rounded-full bg-emerald-100 text-emerald-800 font-semibold">
                    {preview.quantidadeCasadas} casada(s) no sistema
                  </span>
                  {preview.quantidadeNaoEncontradas > 0 && (
                    <span className="px-2.5 py-1 rounded-full bg-amber-100 text-amber-800 font-semibold">
                      {preview.quantidadeNaoEncontradas} não localizada(s)
                    </span>
                  )}
                </div>
                <div className="flex items-center gap-2">
                  <span className="text-gray-600 font-medium">Data do pagamento:</span>
                  <input
                    type="date"
                    value={dataPagamento}
                    onChange={(e) => setDataPagamento(e.target.value)}
                    className="px-2.5 py-1 border border-gray-300 rounded-lg text-xs"
                  />
                </div>
              </div>

              <div className="border border-gray-200 rounded-xl overflow-hidden">
                <div className="overflow-x-auto max-h-80">
                  <table className="w-full text-left text-xs">
                    <thead className="bg-gray-50 border-b border-gray-200 text-[11px] uppercase text-gray-500">
                      <tr>
                        <th className="px-3 py-2.5">Match</th>
                        <th className="px-3 py-2.5">Guia / Paciente</th>
                        <th className="px-3 py-2.5 text-right">Informado</th>
                        <th className="px-3 py-2.5 text-right">Liberado</th>
                        <th className="px-3 py-2.5 text-right">Glosa</th>
                        <th className="px-3 py-2.5">Situação / Motivo ANS</th>
                      </tr>
                    </thead>
                    <tbody className="divide-y divide-gray-100">
                      {preview.itens.map((it, idx) => (
                        <tr key={idx} className={it.casada ? 'bg-white' : 'bg-amber-50/40'}>
                          <td className="px-3 py-2.5 whitespace-nowrap">
                            {it.casada ? (
                              <span className="inline-flex items-center gap-1 text-emerald-700 font-semibold">
                                <Link2 className="h-3.5 w-3.5" /> {it.criterioMatch}
                              </span>
                            ) : (
                              <span className="inline-flex items-center gap-1 text-amber-700 font-medium">
                                <Link2Off className="h-3.5 w-3.5" /> Não achou
                              </span>
                            )}
                          </td>
                          <td className="px-3 py-2.5">
                            <span className="font-semibold text-gray-900 block">
                              {it.nomePacienteSistema || it.nomeBeneficiario || 'Beneficiário'}
                            </span>
                            <span className="text-[10px] text-gray-500">
                              Guia: {it.numeroGuiaOperadora || it.numeroGuiaPrestador || '-'}
                              {it.numeroLoteGuiaSistema ? ` · Sistema: ${it.numeroLoteGuiaSistema}` : ''}
                            </span>
                          </td>
                          <td className="px-3 py-2.5 text-right font-medium">{formatBRL(it.valorInformado)}</td>
                          <td className="px-3 py-2.5 text-right font-bold text-emerald-700">
                            {formatBRL(it.valorLiberado)}
                          </td>
                          <td className="px-3 py-2.5 text-right font-bold text-rose-700">
                            {formatBRL(it.valorGlosa)}
                          </td>
                          <td className="px-3 py-2.5">
                            <span className="font-semibold text-gray-800 block">{it.statusSugerido}</span>
                            {(it.codigoGlosaAns || it.descricaoGlosaAns) && (
                              <span className="text-[10px] text-rose-700 block">
                                {it.codigoGlosaAns ? `[${it.codigoGlosaAns}] ` : ''}
                                {it.descricaoGlosaAns}
                              </span>
                            )}
                          </td>
                        </tr>
                      ))}
                    </tbody>
                  </table>
                </div>
              </div>
            </div>
          )}
        </div>

        {/* Footer */}
        <div className="px-6 py-4 bg-gray-50 border-t border-gray-200 flex items-center justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            disabled={confirming}
            className="px-4 py-2 text-xs font-medium text-gray-600 hover:bg-gray-100 rounded-xl"
          >
            Fechar
          </button>
          {preview && preview.quantidadeCasadas > 0 && (
            <button
              type="button"
              onClick={handleConfirmar}
              disabled={confirming}
              className="px-4 py-2 text-xs font-semibold text-white bg-purple-600 hover:bg-purple-700 rounded-xl flex items-center gap-1.5 disabled:opacity-50"
            >
              {confirming ? <Loader2 className="h-3.5 w-3.5 animate-spin" /> : <CheckCircle2 className="h-3.5 w-3.5" />}
              Aplicar Retorno em {preview.quantidadeCasadas} Guia(s)
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
