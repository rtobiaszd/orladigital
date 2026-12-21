export type CategoriaOrla =
  | "Milho Verde"
  | "Pastel"
  | "Queijo Coalho"
  | "Água de Coco"
  | "Picolé/Açaí"
  | "Cadeira/Guarda-sol";

export const CATEGORIAS_ORLA: CategoriaOrla[] = [
  "Milho Verde",
  "Pastel",
  "Queijo Coalho",
  "Água de Coco",
  "Picolé/Açaí",
  "Cadeira/Guarda-sol",
];

export type StatusFiscalizacao = "REGULAR" | "ADVERTENCIA" | "IRREGULAR";

export interface Ambulante {
  id: string;
  municipio_id: string;
  token_qr: string;
  nome_titular: string;
  cpf: string;
  categoria: CategoriaOrla;
  balneario_permitido: string;
  licenca_mensal_ativa: boolean;
  validade_licenca: string; // YYYY-MM-DD
  vigilancia_sanitaria_ok: boolean;
  ajudante_1?: string;
  ajudante_2?: string;
  owner_uid?: string;
  atualizado_em: string;
}

export interface LogFiscalizacao {
  id: string;
  municipio_id: string;
  ambulante_id: string;
  token_qr: string;
  fiscal_uid: string;
  status: StatusFiscalizacao;
  observacao?: string;
  lat: number;
  lng: number;
  criado_em: string;
}

export function isAmbulanteRegular(amb: Ambulante): boolean {
  const hoje = new Date().toISOString().slice(0, 10);
  return (
    amb.licenca_mensal_ativa &&
    amb.vigilancia_sanitaria_ok &&
    amb.validade_licenca >= hoje
  );
}

export function maskCpf(cpf: string): string {
  const digits = cpf.replace(/\D/g, "");
  if (digits.length < 11) return "***.***.***-**";
  return `***.${digits.slice(3, 6)}.${digits.slice(6, 9)}-**`;
}

export const DEMO_AMBULANTES: Ambulante[] = [
  {
    id: "amb_mat_101",
    municipio_id: "matinhos-pr",
    token_qr: "QR-MAT-101",
    nome_titular: "Carlos Eduardo Mendes",
    cpf: "123.456.789-01",
    categoria: "Água de Coco",
    balneario_permitido: "Balneário Caiobá • Posto 3",
    licenca_mensal_ativa: true,
    validade_licenca: "2027-03-31",
    vigilancia_sanitaria_ok: true,
    ajudante_1: "Mariana Mendes",
    ajudante_2: "Lucas Pereira",
    atualizado_em: new Date().toISOString(),
  },
  {
    id: "amb_mat_102",
    municipio_id: "matinhos-pr",
    token_qr: "QR-MAT-102",
    nome_titular: "Roberto Silva Santos",
    cpf: "987.654.321-09",
    categoria: "Pastel",
    balneario_permitido: "Praia Brava • Setor Sul",
    licenca_mensal_ativa: false,
    validade_licenca: "2025-11-15",
    vigilancia_sanitaria_ok: false,
    ajudante_1: "Diego Santos",
    atualizado_em: new Date().toISOString(),
  },
  {
    id: "amb_mat_103",
    municipio_id: "matinhos-pr",
    token_qr: "QR-MAT-103",
    nome_titular: "Ana Paula Ferreira",
    cpf: "456.789.123-44",
    categoria: "Milho Verde",
    balneario_permitido: "Balneário Flamingo • Posto 2",
    licenca_mensal_ativa: true,
    validade_licenca: "2027-06-30",
    vigilancia_sanitaria_ok: true,
    ajudante_1: "Júlia Ferreira",
    atualizado_em: new Date().toISOString(),
  },
];

export const DEMO_LOGS: LogFiscalizacao[] = [
  {
    id: "log_demo_1",
    municipio_id: "matinhos-pr",
    ambulante_id: "amb_mat_101",
    token_qr: "QR-MAT-101",
    fiscal_uid: "fiscal_mat_01",
    status: "REGULAR",
    observacao: "Crachá legível, isopor higienizado e ajudantes identificados.",
    lat: -25.8185,
    lng: -48.5322,
    criado_em: new Date(Date.now() - 25 * 60000).toISOString(),
  },
  {
    id: "log_demo_2",
    municipio_id: "matinhos-pr",
    ambulante_id: "amb_mat_102",
    token_qr: "QR-MAT-102",
    fiscal_uid: "fiscal_mat_02",
    status: "IRREGULAR",
    observacao: "Licença mensal vencida e sem selo da Vigilância Sanitária.",
    lat: -25.8206,
    lng: -48.5338,
    criado_em: new Date(Date.now() - 55 * 60000).toISOString(),
  },
];
