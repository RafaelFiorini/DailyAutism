import { useState, useEffect, type FormEvent } from 'react';
import { X, AlertTriangle, Loader2 } from 'lucide-react';
import { financeiroService } from '../services/financeiroService';
import type { GuiaFaturamento, RegistrarGlosaGuiaInput } from '../types/financeiro';

interface RegistrarGlosaModalProps {
  guia: GuiaFaturamento | null;
  onClose: () => void;
  onSaved: () => void;
}

const formatBRL = (v?: number | null) =>
  (v ?? 0).toLocaleString('pt-BR', { style: 'currency', currency: 'BRL' });

export default function RegistrarGlosaModal({ guia, onClose, onSaved }: RegistrarGlosaModalProps) {
  const [status, setStatus] = useState<'GLOSADA' | 'PAGA_PARCIALMENTE' | 'EM_RECURSO_GLOSA'>('GLOSADA');
  const [valorPago, setValorPago] = useState('0');
  const [valorImpostoRetido, setValorImpostoRetido] = useState('0');
  const [codigoGlosaAns, setCodigoGlosaAns] = useState('');
  const [motivoGlosa, setMotivoGlosa] = useState('');
  const [saving, setSaving] = useState(false);
  const [erro, setErro] = useState('');

  useEffect(() => {
    if (guia) {
      setStatus(
        guia.status === 'PAGA_PARCIALMENTE' || guia.status === 'EM_RECURSO_GLOSA'
          ? guia.status
          : 'GLOSADA'
      );
      setValorPago(guia.valorPago != null ? String(guia.valorPago) : '0');
      setValorImpostoRetido(guia.valorImpostoRetido != null ? String(guia.valorImpostoRetido) : '0');
      setCodigoGlosaAns(guia.codigoGlosaAns || '');
      setMotivoGlosa(guia.motivoGlosa || '');
      setErro('');
    }
  }, [guia]);

  if (!guia) return null;

  const pagoNum = Number(valorPago) || 0;
  const impostoNum = Number(valorImpostoRetido) || 0;
  const glosaCalculada = Math.max(0, Number(((guia.valorTotal || 0) - pagoNum - impostoNum).toFixed(2)));

  const handleSubmit = async (e: FormEvent) => {
    e.preventDefault();
    setSaving(true);
    setErro('');
    try {
      const payload: RegistrarGlosaGuiaInput = {
        status,
        valorPago: pagoNum,
        valorImpostoRetido: impostoNum,
        valorGlosado: glosaCalculada,
        codigoGlosaAns: codigoGlosaAns.trim() || undefined,
        motivoGlosa: motivoGlosa.trim() || undefined,
      };
      await financeiroService.registrarGlosaGuia(guia.idGuiaFaturamento, payload);
      onSaved();
      onClose();
    } catch (err: any) {
      setErro(err?.response?.data?.message || err?.message || 'Erro ao registrar glosa/recurso.');
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/50 backdrop-blur-xs flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl max-w-lg w-full shadow-2xl border border-gray-200 overflow-hidden">
        <div className="flex items-center justify-between px-5 py-4 border-b border-gray-100">
          <div className="flex items-center gap-2">
            <AlertTriangle className="h-5 w-5 text-rose-600" />
            <div>
              <h3 className="text-sm font-bold text-gray-900">Registrar Glosa / Recurso</h3>
              <p className="text-[11px] text-gray-500">
                {guia.numeroLoteGuia} · {guia.nomePaciente} · Bruto: {formatBRL(guia.valorTotal)}
              </p>
            </div>
          </div>
          <button onClick={onClose} className="p-1 text-gray-400 hover:text-gray-600 rounded-lg">
            <X className="h-4 w-4" />
          </button>
        </div>

        <form onSubmit={handleSubmit} className="p-5 space-y-4">
          {erro && (
            <div className="p-3 bg-red-50 border border-red-200 rounded-xl text-xs text-red-700">{erro}</div>
          )}

          <div>
            <label className="block text-xs font-semibold text-gray-700 mb-1">Situação da Guia</label>
            <select
              value={status}
              onChange={(e) => setStatus(e.target.value as any)}
              className="w-full px-3 py-2 text-xs border border-gray-200 rounded-xl bg-white"
            >
              <option value="GLOSADA">Glosada (não paga / aguardando análise)</option>
              <option value="PAGA_PARCIALMENTE">Paga Parcialmente (glosa parcial)</option>
              <option value="EM_RECURSO_GLOSA">Em Recurso de Glosa (reapresentada ao plano)</option>
            </select>
          </div>

          <div className="grid grid-cols-3 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-gray-600 mb-1">Valor Pago (R$)</label>
              <input
                type="number"
                step="0.01"
                min="0"
                value={valorPago}
                onChange={(e) => setValorPago(e.target.value)}
                className="w-full px-2.5 py-2 text-xs border border-gray-200 rounded-xl"
              />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-gray-600 mb-1">Imposto Retido (R$)</label>
              <input
                type="number"
                step="0.01"
                min="0"
                value={valorImpostoRetido}
                onChange={(e) => setValorImpostoRetido(e.target.value)}
                className="w-full px-2.5 py-2 text-xs border border-gray-200 rounded-xl"
              />
            </div>
            <div>
              <label className="block text-[11px] font-semibold text-gray-600 mb-1">Valor Glosado</label>
              <div className="px-2.5 py-2 text-xs font-bold text-rose-700 bg-rose-50 border border-rose-200 rounded-xl">
                {formatBRL(glosaCalculada)}
              </div>
            </div>
          </div>

          <div className="grid grid-cols-1 md:grid-cols-3 gap-3">
            <div>
              <label className="block text-[11px] font-semibold text-gray-600 mb-1">Cód. Glosa ANS (opc.)</label>
              <input
                type="text"
                placeholder="Ex: 1702"
                value={codigoGlosaAns}
                onChange={(e) => setCodigoGlosaAns(e.target.value)}
                className="w-full px-2.5 py-2 text-xs border border-gray-200 rounded-xl"
              />
            </div>
            <div className="md:col-span-2">
              <label className="block text-[11px] font-semibold text-gray-600 mb-1">Motivo / Observação</label>
              <input
                type="text"
                placeholder="Ex: Divergência na guia ou ausência de assinatura"
                value={motivoGlosa}
                onChange={(e) => setMotivoGlosa(e.target.value)}
                className="w-full px-2.5 py-2 text-xs border border-gray-200 rounded-xl"
              />
            </div>
          </div>

          <div className="flex justify-end gap-2 pt-2 border-t border-gray-100">
            <button
              type="button"
              onClick={onClose}
              disabled={saving}
              className="px-4 py-2 text-xs font-medium text-gray-600 hover:bg-gray-100 rounded-xl"
            >
              Cancelar
            </button>
            <button
              type="submit"
              disabled={saving}
              className="px-4 py-2 text-xs font-semibold text-white bg-rose-600 hover:bg-rose-700 rounded-xl flex items-center gap-1.5 disabled:opacity-50"
            >
              {saving && <Loader2 className="h-3.5 w-3.5 animate-spin" />}
              Salvar Situação
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
