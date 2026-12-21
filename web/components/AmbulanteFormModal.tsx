"use client";

import React, { useState } from "react";
import { X } from "lucide-react";
import {
  type Ambulante,
  CATEGORIAS_ORLA,
  type CategoriaOrla,
} from "@/lib/types";
import { DEFAULT_MUNICIPIO_ID } from "@/lib/firebase";

interface AmbulanteFormModalProps {
  initial?: Ambulante | null;
  onSave: (data: Omit<Ambulante, "id" | "atualizado_em">, existingId?: string) => void;
  onClose: () => void;
}

export function AmbulanteFormModal({
  initial,
  onSave,
  onClose,
}: AmbulanteFormModalProps) {
  const [nomeTitular, setNomeTitular] = useState(initial?.nome_titular || "");
  const [cpf, setCpf] = useState(initial?.cpf || "");
  const [tokenQr, setTokenQr] = useState(
    initial?.token_qr || `QR-MAT-${Math.floor(200 + Math.random() * 799)}`
  );
  const [categoria, setCategoria] = useState<CategoriaOrla>(
    initial?.categoria || "Água de Coco"
  );
  const [balneario, setBalneario] = useState(
    initial?.balneario_permitido || "Balneário Caiobá • Posto 3"
  );
  const [validade, setValidade] = useState(
    initial?.validade_licenca || "2027-03-31"
  );
  const [licencaAtiva, setLicencaAtiva] = useState(
    initial?.licenca_mensal_ativa ?? true
  );
  const [vigilanciaOk, setVigilanciaOk] = useState(
    initial?.vigilancia_sanitaria_ok ?? true
  );
  const [ajudante1, setAjudante1] = useState(initial?.ajudante_1 || "");
  const [ajudante2, setAjudante2] = useState(initial?.ajudante_2 || "");

  function handleSubmit(e: React.FormEvent) {
    e.preventDefault();
    if (!nomeTitular.trim() || !cpf.trim() || !tokenQr.trim()) return;
    onSave(
      {
        municipio_id: initial?.municipio_id || DEFAULT_MUNICIPIO_ID,
        token_qr: tokenQr.trim().toUpperCase(),
        nome_titular: nomeTitular.trim(),
        cpf: cpf.trim(),
        categoria,
        balneario_permitido: balneario.trim(),
        licenca_mensal_ativa: licencaAtiva,
        validade_licenca: validade,
        vigilancia_sanitaria_ok: vigilanciaOk,
        ajudante_1: ajudante1.trim() || undefined,
        ajudante_2: ajudante2.trim() || undefined,
      },
      initial?.id
    );
  }

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <form
        onSubmit={handleSubmit}
        className="bg-white rounded-2xl shadow-2xl max-w-lg w-full overflow-hidden border border-slate-200"
      >
        <div className="flex items-center justify-between px-5 py-3 bg-orla-navy text-white">
          <h3 className="font-bold text-base">
            {initial ? "Editar Ambulante" : "Novo Ambulante"}
          </h3>
          <button
            type="button"
            onClick={onClose}
            className="p-1.5 rounded-lg hover:bg-white/15"
            aria-label="Fechar"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div className="p-5 grid grid-cols-1 sm:grid-cols-2 gap-3.5 max-h-[70vh] overflow-y-auto">
          <div className="sm:col-span-2">
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Nome Completo do Titular *
            </label>
            <input
              required
              value={nomeTitular}
              onChange={(e) => setNomeTitular(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              CPF *
            </label>
            <input
              required
              placeholder="000.000.000-00"
              value={cpf}
              onChange={(e) => setCpf(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Token QR *
            </label>
            <input
              required
              value={tokenQr}
              onChange={(e) => setTokenQr(e.target.value.toUpperCase())}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm font-mono focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Categoria
            </label>
            <select
              value={categoria}
              onChange={(e) => setCategoria(e.target.value as CategoriaOrla)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white focus:border-orla-navy focus:outline-none"
            >
              {CATEGORIAS_ORLA.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </select>
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Validade da Licença
            </label>
            <input
              type="date"
              required
              value={validade}
              onChange={(e) => setValidade(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div className="sm:col-span-2">
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Balneário / Setor Permitido
            </label>
            <input
              required
              value={balneario}
              onChange={(e) => setBalneario(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Ajudante 1 (Opcional)
            </label>
            <input
              value={ajudante1}
              onChange={(e) => setAjudante1(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-orla-navy focus:outline-none"
            />
          </div>

          <div>
            <label className="text-xs font-bold text-slate-700 block mb-1">
              Ajudante 2 (Opcional)
            </label>
            <input
              value={ajudante2}
              onChange={(e) => setAjudante2(e.target.value)}
              className="w-full rounded-lg border border-slate-300 px-3 py-2 text-sm focus:border-orla-navy focus:outline-none"
            />
          </div>

          <label className="flex items-center gap-2 text-sm font-semibold text-slate-800 cursor-pointer">
            <input
              type="checkbox"
              checked={licencaAtiva}
              onChange={(e) => setLicencaAtiva(e.target.checked)}
              className="w-4 h-4 accent-emerald-700"
            />
            Licença do mês paga
          </label>

          <label className="flex items-center gap-2 text-sm font-semibold text-slate-800 cursor-pointer">
            <input
              type="checkbox"
              checked={vigilanciaOk}
              onChange={(e) => setVigilanciaOk(e.target.checked)}
              className="w-4 h-4 accent-emerald-700"
            />
            Vigilância Sanitária aprovada
          </label>
        </div>

        <div className="px-5 py-3.5 bg-slate-50 border-t border-slate-200 flex justify-end gap-2">
          <button
            type="button"
            onClick={onClose}
            className="px-4 py-2 text-sm font-semibold rounded-lg border border-slate-300 text-slate-700 hover:bg-white"
          >
            Cancelar
          </button>
          <button
            type="submit"
            className="px-4 py-2 text-sm font-bold rounded-lg bg-orla-navy text-white hover:bg-orla-teal transition"
          >
            Salvar Ambulante
          </button>
        </div>
      </form>
    </div>
  );
}
