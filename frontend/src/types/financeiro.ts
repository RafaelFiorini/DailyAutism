export type ModalidadeContratoParticular = 'POR_SESSOES' | 'POR_PERIODO_MENSAL';
export type StatusPagamentoContrato = 'PENDENTE' | 'PAGO' | 'CANCELADO';
export type StatusContratoParticular = 'ATIVO' | 'CONCLUIDO' | 'CANCELADO';
export type TipoMovimentacaoContrato = 'ABATIMENTO' | 'ESTORNO' | 'AJUSTE_MANUAL';

export interface TabelaPreco {
  idTabelaPreco: string;
  idClinica: string;
  nomeClinica?: string | null;
  idTipoCompromisso: string;
  nomeTipoCompromisso?: string | null;
  idPlanoSaude?: string | null;
  nomePlanoSaude?: string | null;
  valorSessao: number;
  particular: boolean;
}

export interface SaveTabelaPrecoInput {
  idClinica?: string;
  idTipoCompromisso: string;
  idPlanoSaude?: string | null;
  valorSessao: number;
}

export interface PacoteParticularItem {
  idPacoteItem?: string;
  idTipoCompromisso: string;
  nomeTipoCompromisso?: string | null;
  quantidadeSessoes: number;
}

export interface PacoteParticular {
  idPacote: string;
  idClinica: string;
  nomeClinica?: string | null;
  nomePacote: string;
  descricao?: string | null;
  valorTotalPacote: number;
  valorSemDescontoCalculado?: number | null;
  validadeMesesSugerida?: number | null;
  totalSessoes: number;
  itens: PacoteParticularItem[];
}

export interface SavePacoteParticularInput {
  idClinica?: string;
  nomePacote: string;
  descricao?: string;
  valorTotalPacote: number;
  validadeMesesSugerida?: number;
  itens: {
    idTipoCompromisso: string;
    quantidadeSessoes: number;
  }[];
}

export interface ClinicaPlanoPrazo {
  idClinicaPlanoSaude: string;
  idClinica: string;
  nomeClinica?: string | null;
  idPlanoSaude: string;
  nomePlano?: string | null;
  operadora?: string | null;
  diaCorteEnvio?: number | null;
  prazoPagamentoDias: number;
  percentualRetencaoPadrao?: number | null;
}

export interface SaveClinicaPlanoPrazoInput {
  idClinica: string;
  idPlanoSaude: string;
  diaCorteEnvio?: number;
  prazoPagamentoDias?: number;
  percentualRetencaoPadrao?: number | null;
}

export interface MovimentacaoContrato {
  idMovimentacao: string;
  idCompromisso?: string | null;
  tituloCompromisso?: string | null;
  tipoMovimentacao: TipoMovimentacaoContrato;
  quantidade: number;
  dataMovimentacao: string;
  observacao?: string | null;
}

export interface ContratoItem {
  idContratoItem: string;
  idTipoCompromisso: string;
  nomeTipoCompromisso?: string | null;
  quantidadeContratada: number;
  quantidadeConsumida: number;
  quantidadeRestante: number;
  valorUnitarioReferencia?: number | null;
  movimentacoes: MovimentacaoContrato[];
}

export interface ContratoParticular {
  idContratoParticular: string;
  idClinica: string;
  nomeClinica?: string | null;
  idPaciente: string;
  nomePaciente?: string | null;
  idResponsavel?: string | null;
  nomeResponsavel?: string | null;
  idPacoteOrigem?: string | null;
  nomePacoteOrigem?: string | null;
  descricao: string;
  modalidade: ModalidadeContratoParticular;
  dataInicio: string;
  dataFimPrevista?: string | null;
  valorCobrado: number;
  statusPagamento: StatusPagamentoContrato;
  dataPagamento?: string | null;
  formaPagamento?: string | null;
  statusContrato: StatusContratoParticular;
  totalSessoesContratadas: number;
  totalSessoesConsumidas: number;
  totalSessoesRestantes: number;
  itens: ContratoItem[];
}

export interface SaveContratoParticularInput {
  idClinica?: string;
  idPaciente: string;
  idResponsavel?: string;
  idPacote?: string;
  multiplicadorMeses?: number;
  descricao?: string;
  modalidade?: ModalidadeContratoParticular;
  dataInicio?: string;
  dataFimPrevista?: string;
  valorCobrado?: number;
  pagoNaContratacao?: boolean;
  dataPagamento?: string;
  formaPagamento?: string;
  itens?: {
    idTipoCompromisso: string;
    quantidadeContratada: number;
  }[];
}

export type StatusGuiaFaturamento =
  | 'RASCUNHO'
  | 'AGUARDANDO_ASSINATURA'
  | 'ASSINADA'
  | 'ENVIADA_CONVENIO'
  | 'PAGA'
  | 'PAGA_PARCIALMENTE'
  | 'GLOSADA'
  | 'EM_RECURSO_GLOSA'
  | 'CANCELADA';

export type ProvedorAssinatura = 'INTERNO_DAILYAUTISM' | 'GOV_BR';

export interface SessaoElegivel {
  idCompromisso: string;
  tituloCompromisso: string;
  dataHoraAtendimento: string;
  idTipoCompromisso: string;
  nomeTipoCompromisso: string;
  nomeProfissional: string;
  conselhoProfissional?: string | null;
  valorUnitarioConvenio: number;
}

export interface GuiaFaturamentoItem {
  idGuiaItem: string;
  idCompromisso: string;
  dataHoraAtendimento: string;
  tipoCompromissoNome: string;
  profissionalNome: string;
  conselhoProfissional?: string | null;
  valorUnitarioConvenio: number;
}

export interface GuiaFaturamento {
  idGuiaFaturamento: string;
  idClinica: string;
  nomeClinica?: string | null;
  idPaciente: string;
  nomePaciente?: string | null;
  idPlanoSaude: string;
  nomePlanoSaude?: string | null;
  idResponsavel?: string | null;
  nomeResponsavel?: string | null;
  numeroLoteGuia: string;
  numeroCarteirinha?: string | null;
  numeroGuiaOperadora?: string | null;
  competenciaInicio: string;
  competenciaFim: string;
  valorTotal: number;
  status: StatusGuiaFaturamento;
  provedorAssinatura?: ProvedorAssinatura | null;
  assinadoPorNome?: string | null;
  assinadoPorCpf?: string | null;
  dataHoraAssinatura?: string | null;
  codigoVerificador?: string | null;
  hashPdfOriginal?: string | null;
  hashPdfAssinado?: string | null;
  dataEnvioConvenio?: string | null;
  dataPrevisaoPagamento?: string | null;
  dataPagamento?: string | null;
  valorPago?: number | null;
  valorImpostoRetido?: number | null;
  valorGlosado?: number | null;
  motivoGlosa?: string | null;
  codigoGlosaAns?: string | null;
  dataRecursoGlosa?: string | null;
  protocoloLoteEnvio?: string | null;
  observacoes?: string | null;
  itens: GuiaFaturamentoItem[];
}

export interface RegistrarGlosaGuiaInput {
  status: 'GLOSADA' | 'PAGA_PARCIALMENTE' | 'EM_RECURSO_GLOSA';
  valorPago?: number;
  valorImpostoRetido?: number;
  valorGlosado?: number;
  motivoGlosa?: string;
  codigoGlosaAns?: string;
  dataRecursoGlosa?: string;
  dataPagamento?: string;
}

export interface BorderoEnvio {
  chaveBordero: string;
  protocoloLoteEnvio?: string | null;
  idClinica?: string | null;
  idPlanoSaude?: string | null;
  nomePlanoSaude: string;
  dataEnvioConvenio?: string | null;
  dataPrevisaoPagamento?: string | null;
  percentualRetencaoPadrao?: number | null;
  quantidadeGuias: number;
  quantidadePendentes: number;
  quantidadePagas: number;
  quantidadeGlosadas: number;
  valorTotalEnviado: number;
  valorTotalPago: number;
  valorTotalImpostoRetido: number;
  valorTotalGlosado: number;
  guias: GuiaFaturamento[];
}

export interface SimularConciliacaoBorderoInput {
  idClinica?: string;
  idPlanoSaude?: string;
  protocoloLoteEnvio?: string;
  dataEnvioConvenio?: string;
  idsGuias?: string[];
  valorRecebido: number;
  percentualRetencao?: number;
  tolerancia?: number;
}

export interface ConfirmarConciliacaoBorderoInput {
  idsGuiasPagas: string[];
  idsGuiasGlosadas: string[];
  aplicarRetencaoImposto: boolean;
  percentualRetencao?: number;
  dataPagamento?: string;
  motivoGlosaPadrao?: string;
}

export interface GuiaResumoConciliacao {
  idGuiaFaturamento: string;
  numeroLoteGuia: string;
  nomePaciente: string;
  valorBruto: number;
  valorImpostoEstimado: number;
  valorLiquidoEstimado: number;
  quantidadeSessoes: number;
  resumoEspecialidades: string;
}

export interface SugestaoGlosaParcial {
  especialidade: string;
  valorUnitario: number;
  quantidadeSessoesEstimada: number;
  valorTotalEstimado: number;
  descricao: string;
}

export interface CenarioConciliacao {
  indice: number;
  exato: boolean;
  somaNotasPagasBruto: number;
  somaImpostoRetido: number;
  somaNotasPagasLiquido: number;
  somaNotasGlosadasBruto: number;
  diferencaResidual: number;
  guiasPagas: GuiaResumoConciliacao[];
  guiasGlosadas: GuiaResumoConciliacao[];
  sugestoesGlosaParcial: SugestaoGlosaParcial[];
}

export interface AnaliseConciliacao {
  tipo: 'BRUTO' | 'LIQUIDO';
  titulo: string;
  resumoDiagnostico: string;
  semGlosaApenasImposto: boolean;
  matchExato: boolean;
  totalImpostoEstimadoSobreTodas: number;
  totalLiquidoEsperadoSobreTodas: number;
  cenarios: CenarioConciliacao[];
}

export interface ResultadoConciliacaoBordero {
  quantidadeGuiasAnalisadas: number;
  valorTotalBrutoEnviado: number;
  valorRecebido: number;
  diferencaBruta: number;
  percentualRetencaoUtilizado: number;
  toleranciaUtilizada: number;
  visaoBruta: AnaliseConciliacao;
  visaoLiquida: AnaliseConciliacao;
}

export interface ItemRetornoTiss {
  numeroGuiaPrestador?: string | null;
  numeroGuiaOperadora?: string | null;
  numeroCarteirinha?: string | null;
  nomeBeneficiario?: string | null;
  valorInformado: number;
  valorLiberado: number;
  valorGlosa: number;
  codigoGlosaAns?: string | null;
  descricaoGlosaAns?: string | null;
  statusSugerido: StatusGuiaFaturamento;
  casada: boolean;
  criterioMatch?: string | null;
  idGuiaFaturamento?: string | null;
  numeroLoteGuiaSistema?: string | null;
  nomePacienteSistema?: string | null;
  valorTotalSistema?: number | null;
}

export interface ResultadoImportacaoTiss {
  nomeArquivo?: string | null;
  versaoTiss?: string | null;
  registroAnsOperadora?: string | null;
  nomeOperadora?: string | null;
  numeroLote?: string | null;
  numeroProtocolo?: string | null;
  dataPagamento?: string | null;
  valorTotalInformado: number;
  valorTotalProcessado: number;
  valorTotalLiberado: number;
  valorTotalGlosado: number;
  quantidadeGuiasXml: number;
  quantidadeCasadas: number;
  quantidadeNaoEncontradas: number;
  itens: ItemRetornoTiss[];
}

export interface ConfirmarRetornoTissInput {
  dataPagamento?: string;
  itens: {
    idGuiaFaturamento: string;
    status: StatusGuiaFaturamento;
    valorPago?: number;
    valorGlosado?: number;
    codigoGlosaAns?: string;
    motivoGlosa?: string;
  }[];
}

export interface GerarGuiaFaturamentoInput {
  idClinica?: string;
  idPaciente: string;
  idPlanoSaude: string;
  idResponsavel?: string;
  competenciaInicio: string;
  competenciaFim: string;
  idsCompromissos?: string[];
  observacoes?: string;
  liberarParaAssinatura?: boolean;
}

export interface EnviarLoteGuiasInput {
  idClinica?: string;
  idPlanoSaude: string;
  idsGuias?: string[];
  dataEnvio?: string;
}

export interface ResultadoLoteGuias {
  idPlanoSaude: string;
  nomePlano: string;
  protocoloLoteEnvio?: string | null;
  quantidadeGuias: number;
  valorTotal: number;
  dataEnvio: string;
  dataPrevisaoPagamento: string;
  prazoPagamentoDias: number;
  idsGuiasEnviadas: string[];
}

export interface LancamentoRepasseProfissional {
  idLancamento: string;
  idProfissional?: string;
  nomeProfissional?: string;
  idClinica?: string;
  nomeClinica?: string;
  idPaciente?: string;
  nomePaciente?: string;
  idCompromisso?: string;
  tituloCompromisso?: string;
  dataCompetencia: string;
  dataAtendimento: string;
  tipoOrigem: 'CLINICA_FIXO' | 'CLINICA_PERCENTUAL' | 'PARTICULAR_DIRETO';
  valorBruto?: number;
  percentualRepasse?: number;
  valorLiquidoRepasse: number;
  statusPagamento: 'PENDENTE' | 'PAGO' | 'CANCELADO';
  dataPagamento?: string;
  observacoes?: string;
}

export interface TotalPorOrigem {
  idOrigem: string;
  nomeOrigem: string;
  isParticular: boolean;
  total: number;
  totalRecebido: number;
  totalPendente: number;
  quantidadeSessoes: number;
}

export interface ResumoFinanceiroProfissional {
  competencia: string;
  totalFaturado: number;
  totalRecebido: number;
  totalPendente: number;
  quantidadeTotalSessoes: number;
  valorSessaoParticularPadrao?: number;
  totaisPorOrigem: TotalPorOrigem[];
}

