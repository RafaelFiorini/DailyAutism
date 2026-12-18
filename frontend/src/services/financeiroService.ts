import api from './api';
import type {
  BorderoEnvio,
  ClinicaPlanoPrazo,
  ConfirmarConciliacaoBorderoInput,
  ConfirmarRetornoTissInput,
  ContratoParticular,
  EnviarLoteGuiasInput,
  GerarGuiaFaturamentoInput,
  GuiaFaturamento,
  PacoteParticular,
  RegistrarGlosaGuiaInput,
  ResultadoConciliacaoBordero,
  ResultadoImportacaoTiss,
  ResultadoLoteGuias,
  SaveClinicaPlanoPrazoInput,
  SaveContratoParticularInput,
  SavePacoteParticularInput,
  SaveTabelaPrecoInput,
  SessaoElegivel,
  SimularConciliacaoBorderoInput,
  StatusGuiaFaturamento,
  TabelaPreco,
} from '../types/financeiro';

export const financeiroService = {
  // Tabela de preços
  async listPrecos(clinicaId?: string): Promise<TabelaPreco[]> {
    const { data } = await api.get<TabelaPreco[]>('/financeiro/precos', {
      params: clinicaId ? { clinicaId } : undefined,
    });
    return data;
  },

  async savePreco(input: SaveTabelaPrecoInput): Promise<TabelaPreco> {
    const { data } = await api.post<TabelaPreco>('/financeiro/precos', input);
    return data;
  },

  async deletePreco(id: string): Promise<void> {
    await api.delete(`/financeiro/precos/${id}`);
  },

  // Pacotes particulares
  async listPacotes(clinicaId?: string): Promise<PacoteParticular[]> {
    const { data } = await api.get<PacoteParticular[]>('/financeiro/pacotes', {
      params: clinicaId ? { clinicaId } : undefined,
    });
    return data;
  },

  async createPacote(input: SavePacoteParticularInput): Promise<PacoteParticular> {
    const { data } = await api.post<PacoteParticular>('/financeiro/pacotes', input);
    return data;
  },

  async updatePacote(id: string, input: SavePacoteParticularInput): Promise<PacoteParticular> {
    const { data } = await api.put<PacoteParticular>(`/financeiro/pacotes/${id}`, input);
    return data;
  },

  async deletePacote(id: string): Promise<void> {
    await api.delete(`/financeiro/pacotes/${id}`);
  },

  // Prazos de convênios por clínica
  async listPrazosConvenios(clinicaId?: string): Promise<ClinicaPlanoPrazo[]> {
    const { data } = await api.get<ClinicaPlanoPrazo[]>('/financeiro/convenios-prazos', {
      params: clinicaId ? { clinicaId } : undefined,
    });
    return data;
  },

  async savePrazoConvenio(input: SaveClinicaPlanoPrazoInput): Promise<ClinicaPlanoPrazo> {
    const { data } = await api.post<ClinicaPlanoPrazo>('/financeiro/convenios-prazos', input);
    return data;
  },

  // Contratos particulares
  async listContratosParticulares(params?: {
    clinicaId?: string;
    pacienteId?: string;
  }): Promise<ContratoParticular[]> {
    const { data } = await api.get<ContratoParticular[]>('/financeiro/contratos-particulares', {
      params,
    });
    return data;
  },

  async createContratoParticular(input: SaveContratoParticularInput): Promise<ContratoParticular> {
    const { data } = await api.post<ContratoParticular>('/financeiro/contratos-particulares', input);
    return data;
  },

  async registrarPagamentoContrato(
    id: string,
    payload?: { dataPagamento?: string; formaPagamento?: string }
  ): Promise<ContratoParticular> {
    const { data } = await api.patch<ContratoParticular>(
      `/financeiro/contratos-particulares/${id}/pagar`,
      payload || {}
    );
    return data;
  },

  async cancelarContratoParticular(id: string): Promise<ContratoParticular> {
    const { data } = await api.patch<ContratoParticular>(
      `/financeiro/contratos-particulares/${id}/cancelar`
    );
    return data;
  },

  // Faturamento de Convênios & Guias PDF (Etapa 2)
  async listSessoesElegiveis(params: {
    clinicaId?: string;
    pacienteId: string;
    planoSaudeId: string;
    inicio: string;
    fim: string;
  }): Promise<SessaoElegivel[]> {
    const { data } = await api.get<SessaoElegivel[]>(
      '/financeiro/guias-convenio/sessoes-elegiveis',
      { params }
    );
    return data;
  },

  async listGuiasConvenio(params?: {
    clinicaId?: string;
    status?: StatusGuiaFaturamento;
  }): Promise<GuiaFaturamento[]> {
    const { data } = await api.get<GuiaFaturamento[]>('/financeiro/guias-convenio', { params });
    return data;
  },

  async gerarGuiaConvenio(input: GerarGuiaFaturamentoInput): Promise<GuiaFaturamento> {
    const { data } = await api.post<GuiaFaturamento>('/financeiro/guias-convenio', input);
    return data;
  },

  async liberarGuiaAssinatura(id: string): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/liberar-assinatura`
    );
    return data;
  },

  async assinarGuia(id: string, senhaConfirmacao: string): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/assinar`,
      { senhaConfirmacao }
    );
    return data;
  },

  async enviarGuiaConvenio(id: string, dataEnvio?: string): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/enviar`,
      dataEnvio ? { dataEnvio } : {}
    );
    return data;
  },

  async registrarPagamentoGuia(id: string, dataPagamento?: string): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/pagar`,
      dataPagamento ? { dataPagamento } : {}
    );
    return data;
  },

  async cancelarGuiaConvenio(id: string): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/cancelar`
    );
    return data;
  },

  async downloadGuiaPdf(id: string): Promise<Blob> {
    const { data } = await api.get(`/financeiro/guias-convenio/${id}/pdf`, {
      responseType: 'blob',
    });
    return data;
  },

  async enviarLoteConvenio(input: EnviarLoteGuiasInput): Promise<ResultadoLoteGuias> {
    const { data } = await api.post<ResultadoLoteGuias>(
      '/financeiro/guias-convenio/lote/enviar',
      input
    );
    return data;
  },

  async registrarGlosaGuia(id: string, input: RegistrarGlosaGuiaInput): Promise<GuiaFaturamento> {
    const { data } = await api.patch<GuiaFaturamento>(
      `/financeiro/guias-convenio/${id}/glosa`,
      input
    );
    return data;
  },

  async listBorderos(params?: {
    clinicaId?: string;
    planoSaudeId?: string;
  }): Promise<BorderoEnvio[]> {
    const { data } = await api.get<BorderoEnvio[]>('/financeiro/guias-convenio/borderos', {
      params,
    });
    return data;
  },

  async simularConciliacaoBordero(
    input: SimularConciliacaoBorderoInput
  ): Promise<ResultadoConciliacaoBordero> {
    const { data } = await api.post<ResultadoConciliacaoBordero>(
      '/financeiro/guias-convenio/conciliar/simular',
      input
    );
    return data;
  },

  async confirmarConciliacaoBordero(
    input: ConfirmarConciliacaoBorderoInput
  ): Promise<GuiaFaturamento[]> {
    const { data } = await api.post<GuiaFaturamento[]>(
      '/financeiro/guias-convenio/conciliar/confirmar',
      input
    );
    return data;
  },

  async simularImportacaoTiss(
    arquivo: File,
    clinicaId?: string
  ): Promise<ResultadoImportacaoTiss> {
    const formData = new FormData();
    formData.append('arquivo', arquivo);
    const { data } = await api.post<ResultadoImportacaoTiss>(
      '/financeiro/guias-convenio/tiss/retorno/simular',
      formData,
      {
        params: clinicaId ? { clinicaId } : undefined,
        headers: { 'Content-Type': 'multipart/form-data' },
      }
    );
    return data;
  },

  async confirmarImportacaoTiss(
    input: ConfirmarRetornoTissInput
  ): Promise<GuiaFaturamento[]> {
    const { data } = await api.post<GuiaFaturamento[]>(
      '/financeiro/guias-convenio/tiss/retorno/confirmar',
      input
    );
    return data;
  },

  async downloadXmlTissBordero(idsGuias: string[], numeroLote?: string | null): Promise<Blob> {
    const { data } = await api.post(
      '/financeiro/guias-convenio/tiss/envio/xml',
      { idsGuias, numeroLote: numeroLote || undefined },
      { responseType: 'blob' }
    );
    return data;
  },

  async downloadPacoteZipBordero(idsGuias: string[], numeroLote?: string | null): Promise<Blob> {
    const { data } = await api.post(
      '/financeiro/guias-convenio/tiss/envio/pacote-zip',
      { idsGuias, numeroLote: numeroLote || undefined },
      { responseType: 'blob' }
    );
    return data;
  },

  // =================== FINANCEIRO PROFISSIONAL ===================
  async getResumoProfissional(mesAno?: string) {
    const { data } = await api.get('/financeiro/profissional/resumo', {
      params: mesAno ? { mesAno } : {},
    });
    return data;
  },

  async listLancamentosProfissional(params?: { mesAno?: string; idClinica?: string; status?: string }) {
    const { data } = await api.get('/financeiro/profissional/lancamentos', {
      params,
    });
    return data;
  },

  async baixarLancamentoProfissional(id: string, dataPagamento?: string) {
    const { data } = await api.post(`/financeiro/profissional/lancamentos/${id}/baixar`, null, {
      params: dataPagamento ? { dataPagamento } : {},
    });
    return data;
  },

  async reverterLancamentoProfissional(id: string) {
    const { data } = await api.post(`/financeiro/profissional/lancamentos/${id}/reverter`);
    return data;
  },

  async baixarLoteClinicaProfissional(idClinica: string, mesAno?: string, dataPagamento?: string) {
    const { data } = await api.post(`/financeiro/profissional/clinicas/${idClinica}/baixar-mes`, null, {
      params: {
        ...(mesAno ? { mesAno } : {}),
        ...(dataPagamento ? { dataPagamento } : {}),
      },
    });
    return data;
  },

  async configurarValorParticularProfissional(valorSessao: number) {
    const { data } = await api.put('/financeiro/profissional/meu-valor-particular', {
      valorSessao,
    });
    return data;
  },
};
