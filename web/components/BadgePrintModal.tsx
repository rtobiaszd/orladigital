"use client";

import React, { useEffect, useState } from "react";
import QRCode from "qrcode";
import { Printer, X, ShieldCheck, AlertTriangle } from "lucide-react";
import { type Ambulante, isAmbulanteRegular, maskCpf } from "@/lib/types";

interface BadgePrintModalProps {
  ambulante: Ambulante;
  onClose: () => void;
}

export function BadgePrintModal({ ambulante, onClose }: BadgePrintModalProps) {
  const [qrDataUrl, setQrDataUrl] = useState<string>("");
  const regular = isAmbulanteRegular(ambulante);

  useEffect(() => {
    QRCode.toDataURL(ambulante.token_qr, {
      width: 320,
      margin: 1,
      color: { dark: "#063B52", light: "#FFFFFF" },
    })
      .then(setQrDataUrl)
      .catch(() => setQrDataUrl(""));
  }, [ambulante.token_qr]);

  return (
    <div className="fixed inset-0 z-50 bg-slate-900/60 backdrop-blur-sm flex items-center justify-center p-4">
      <div className="bg-white rounded-2xl shadow-2xl max-w-md w-full overflow-hidden border border-slate-200">
        <div className="flex items-center justify-between px-5 py-3 bg-orla-navy text-white">
          <h3 className="font-bold text-base">Crachá / Adesivo QR Code</h3>
          <button
            onClick={onClose}
            className="p-1.5 rounded-lg hover:bg-white/15 transition"
            aria-label="Fechar"
          >
            <X className="w-5 h-5" />
          </button>
        </div>

        <div id="badge-print-area" className="p-6 flex justify-center bg-slate-50">
          <div className="w-full max-w-[320px] bg-white border-[3px] border-orla-navy rounded-2xl overflow-hidden shadow-md">
            {/* Municipal Crest Header */}
            <div className="bg-orla-navy text-white px-4 py-3 text-center">
              <div className="text-[11px] uppercase tracking-widest text-amber-300 font-bold">
                Prefeitura Municipal • {ambulante.municipio_id.toUpperCase()}
              </div>
              <div className="text-lg font-extrabold tracking-tight">
                ORLA DIGITAL • LICENÇA
              </div>
            </div>

            <div className="p-4 flex flex-col items-center text-center gap-3">
              <div
                className={`w-full py-1.5 px-3 rounded-lg text-xs font-bold flex items-center justify-center gap-1.5 ${
                  regular
                    ? "bg-emerald-700 text-white"
                    : "bg-red-700 text-white"
                }`}
              >
                {regular ? (
                  <>
                    <ShieldCheck className="w-4 h-4" />
                    AUTORIZADO • VIGILÂNCIA OK
                  </>
                ) : (
                  <>
                    <AlertTriangle className="w-4 h-4" />
                    LICENÇA PENDENTE / VENCIDA
                  </>
                )}
              </div>

              {qrDataUrl ? (
                <img
                  src={qrDataUrl}
                  alt={`QR Code ${ambulante.token_qr}`}
                  className="w-44 h-44 border-2 border-slate-200 rounded-xl p-1.5 bg-white"
                />
              ) : (
                <div className="w-44 h-44 border-2 border-dashed border-slate-300 rounded-xl flex items-center justify-center text-xs text-slate-500">
                  Gerando QR...
                </div>
              )}

              <div className="font-mono text-sm font-bold text-orla-navy bg-slate-100 px-3 py-1 rounded-md border border-slate-200">
                {ambulante.token_qr}
              </div>

              <div>
                <div className="text-lg font-extrabold text-slate-900 leading-tight">
                  {ambulante.nome_titular}
                </div>
                <div className="text-xs text-slate-600 font-mono mt-0.5">
                  CPF: {maskCpf(ambulante.cpf)}
                </div>
              </div>

              <div className="w-full grid grid-cols-2 gap-2 text-left text-xs border-t border-slate-200 pt-3">
                <div>
                  <span className="text-slate-500 block">Categoria</span>
                  <span className="font-bold text-slate-900">
                    {ambulante.categoria}
                  </span>
                </div>
                <div>
                  <span className="text-slate-500 block">Validade</span>
                  <span className="font-bold text-slate-900">
                    {ambulante.validade_licenca}
                  </span>
                </div>
                <div className="col-span-2">
                  <span className="text-slate-500 block">Setor Permitido</span>
                  <span className="font-bold text-slate-900">
                    {ambulante.balneario_permitido}
                  </span>
                </div>
                {(ambulante.ajudante_1 || ambulante.ajudante_2) && (
                  <div className="col-span-2">
                    <span className="text-slate-500 block">
                      Ajudantes Autorizados
                    </span>
                    <span className="font-semibold text-slate-800">
                      {[ambulante.ajudante_1, ambulante.ajudante_2]
                        .filter(Boolean)
                        .join(" • ")}
                    </span>
                  </div>
                )}
              </div>
            </div>
          </div>
        </div>

        <div className="px-5 py-4 bg-white border-t border-slate-200 flex items-center justify-end gap-2">
          <button
            onClick={onClose}
            className="px-4 py-2 text-sm font-semibold rounded-lg border border-slate-300 text-slate-700 hover:bg-slate-50"
          >
            Fechar
          </button>
          <button
            onClick={() => window.print()}
            className="px-4 py-2 text-sm font-bold rounded-lg bg-orla-navy text-white hover:bg-orla-teal flex items-center gap-2 transition"
          >
            <Printer className="w-4 h-4" />
            Imprimir / Salvar PDF
          </button>
        </div>
      </div>
    </div>
  );
}
