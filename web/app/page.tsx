"use client";

import React, { useEffect, useMemo, useRef, useState } from "react";
import {
  onAuthStateChanged,
  signInWithEmailAndPassword,
  signOut,
  type User,
} from "firebase/auth";
import {
  collection,
  deleteDoc,
  doc,
  onSnapshot,
  query,
  serverTimestamp,
  setDoc,
  updateDoc,
  where,
} from "firebase/firestore";
import {
  AlertTriangle,
  CheckCircle2,
  ClipboardCheck,
  Edit3,
  ExternalLink,
  LogOut,
  Plus,
  QrCode,
  Search,
  ShieldCheck,
  Trash2,
  Upload,
} from "lucide-react";
import {
  auth,
  db,
  DEFAULT_MUNICIPIO_ID,
  isFirebaseConfigured,
} from "@/lib/firebase";
import {
  type Ambulante,
  CATEGORIAS_ORLA,
  type CategoriaOrla,
  DEMO_AMBULANTES,
  DEMO_LOGS,
  isAmbulanteRegular,
  type LogFiscalizacao,
  maskCpf,
} from "@/lib/types";
import { BadgePrintModal } from "@/components/BadgePrintModal";
import { AmbulanteFormModal } from "@/components/AmbulanteFormModal";
import dynamic from "next/dynamic";

const OrlaLeafletMap = dynamic(
  () => import("@/components/OrlaLeafletMap").then((m) => m.OrlaLeafletMap),
  { ssr: false }
);

export default function PrefeituraDashboard() {
  const [user, setUser] = useState<User | null>(null);
  const [demoSession, setDemoSession] = useState(false);
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [authError, setAuthError] = useState("");

  const [ambulantes, setAmbulantes] = useState<Ambulante[]>(DEMO_AMBULANTES);
  const [logs, setLogs] = useState<LogFiscalizacao[]>(DEMO_LOGS);

  const [searchTerm, setSearchTerm] = useState("");
  const [categoriaFilter, setCategoriaFilter] = useState("TODAS");
  const [balnearioFilter, setBalnearioFilter] = useState("TODOS");
  const [toast, setToast] = useState<string | null>(null);

  const [badgeTarget, setBadgeTarget] = useState<Ambulante | null>(null);
  const [formOpen, setFormOpen] = useState(false);
  const [editing, setEditing] = useState<Ambulante | null>(null);
  const csvInputRef = useRef<HTMLInputElement>(null);

  const showToast = (msg: string) => {
    setToast(msg);
    setTimeout(() => setToast(null), 3500);
  };

  useEffect(() => {
    if (!isFirebaseConfigured || !auth) return;
    return onAuthStateChanged(auth, (u) => {
      setUser(u);
    });
  }, []);

  useEffect(() => {
    if (!isFirebaseConfigured || !db || !user) return;

    const qAmb = query(
      collection(db, "ambulantes"),
      where("municipio_id", "==", DEFAULT_MUNICIPIO_ID)
    );
    const unsubAmb = onSnapshot(qAmb, (snap) => {
      const list: Ambulante[] = snap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          municipio_id: data.municipio_id || DEFAULT_MUNICIPIO_ID,
          token_qr: data.token_qr || d.id,
          nome_titular: data.nome_titular || "",
          cpf: data.cpf || "",
          categoria: (data.categoria as CategoriaOrla) || "Água de Coco",
          balneario_permitido: data.balneario_permitido || "",
          licenca_mensal_ativa: Boolean(data.licenca_mensal_ativa),
          validade_licenca: data.validade_licenca || "2026-12-31",
          vigilancia_sanitaria_ok: Boolean(data.vigilancia_sanitaria_ok),
          ajudante_1: data.ajudante_1 || "",
          ajudante_2: data.ajudante_2 || "",
          owner_uid: data.owner_uid || "",
          atualizado_em:
            data.atualizado_em?.toDate?.()?.toISOString?.() ||
            new Date().toISOString(),
        };
      });
      setAmbulantes(list);
    });

    const qLogs = query(
      collection(db, "logs_fiscalizacao"),
      where("fiscal_uid", "==", user.uid)
    );
    const unsubLogs = onSnapshot(qLogs, (snap) => {
      const list: LogFiscalizacao[] = snap.docs.map((d) => {
        const data = d.data();
        return {
          id: d.id,
          municipio_id: data.municipio_id || DEFAULT_MUNICIPIO_ID,
          ambulante_id: data.ambulante_id || "",
          token_qr: data.token_qr || "",
          fiscal_uid: data.fiscal_uid || "",
          status: data.status || "REGULAR",
          observacao: data.observacao || "",
          lat: Number(data.lat) || -25.8185,
          lng: Number(data.lng) || -48.5322,
          criado_em:
            data.criado_em?.toDate?.()?.toISOString?.() ||
            new Date().toISOString(),
        };
      });
      setLogs(list);
    });

    return () => {
      unsubAmb();
      unsubLogs();
    };
  }, [user]);

  const isAuthenticated = Boolean(user || demoSession);

  async function handleLogin(e: React.FormEvent) {
    e.preventDefault();
    setAuthError("");
    if (!isFirebaseConfigured || !auth) {
      setDemoSession(true);
      showToast("Modo Demo Local ativado (sem variáveis .env do Firebase).");
      return;
    }
    try {
      await signInWithEmailAndPassword(auth, email.trim(), password);
    } catch (err: unknown) {
      setAuthError(
        err instanceof Error ? err.message : "Erro ao entrar no Firebase Auth."
      );
    }
  }

  async function handleSaveAmbulante(
    data: Omit<Ambulante, "id" | "atualizado_em">,
    existingId?: string
  ) {
    const id = existingId || `amb_${Date.now().toString(36)}`;
    if (isFirebaseConfigured && db && user) {
      const payload: Record<string, unknown> = {
        municipio_id: data.municipio_id,
        token_qr: data.token_qr,
        nome_titular: data.nome_titular,
        cpf: data.cpf,
        categoria: data.categoria,
        balneario_permitido: data.balneario_permitido,
        licenca_mensal_ativa: data.licenca_mensal_ativa,
        validade_licenca: data.validade_licenca,
        vigilancia_sanitaria_ok: data.vigilancia_sanitaria_ok,
        owner_uid: user.uid,
        atualizado_em: serverTimestamp(),
      };
      if (data.ajudante_1) payload.ajudante_1 = data.ajudante_1;
      if (data.ajudante_2) payload.ajudante_2 = data.ajudante_2;
      await setDoc(doc(db, "ambulantes", id), payload);
    } else {
      const updated: Ambulante = {
        ...data,
        id,
        atualizado_em: new Date().toISOString(),
      };
      setAmbulantes((prev) =>
        existingId
          ? prev.map((a) => (a.id === existingId ? updated : a))
          : [updated, ...prev]
      );
    }
    setFormOpen(false);
    setEditing(null);
    showToast(existingId ? "Ambulante atualizado!" : "Ambulante cadastrado!");
  }

  async function handleQuickToggle(
    amb: Ambulante,
    field: "licenca_mensal_ativa" | "vigilancia_sanitaria_ok"
  ) {
    const nextVal = !amb[field];
    if (isFirebaseConfigured && db && user) {
      await updateDoc(doc(db, "ambulantes", amb.id), {
        [field]: nextVal,
        atualizado_em: serverTimestamp(),
      });
    } else {
      setAmbulantes((prev) =>
        prev.map((item) =>
          item.id === amb.id
            ? {
                ...item,
                [field]: nextVal,
                atualizado_em: new Date().toISOString(),
              }
            : item
        )
      );
    }
    showToast(
      field === "licenca_mensal_ativa"
        ? `Licença mensal de ${amb.nome_titular}: ${nextVal ? "PAGA" : "INATIVA"}`
        : `Vigilância Sanitária de ${amb.nome_titular}: ${nextVal ? "APROVADA" : "PENDENTE"}`
    );
  }

  async function handleDelete(amb: Ambulante) {
    if (!confirm(`Remover o ambulante ${amb.nome_titular}?`)) return;
    if (isFirebaseConfigured && db && user) {
      await deleteDoc(doc(db, "ambulantes", amb.id));
    } else {
      setAmbulantes((prev) => prev.filter((a) => a.id !== amb.id));
    }
    showToast("Cadastro removido.");
  }

  async function handleCsvUpload(e: React.ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;
    const text = await file.text();
    const lines = text
      .split(/\r?\n/)
      .map((l) => l.trim())
      .filter(Boolean);
    if (lines.length < 2) {
      showToast("CSV vazio ou sem linhas de dados.");
      return;
    }
    // Expected columns: nome_titular,cpf,categoria,balneario_permitido,validade_licenca,token_qr,licenca_mensal_ativa,vigilancia_sanitaria_ok,ajudante_1,ajudante_2
    let imported = 0;
    for (let i = 1; i < lines.length; i++) {
      const cols = lines[i].split(/[;,]/).map((c) => c.trim().replace(/^"|"$/g, ""));
      if (cols.length < 4 || !cols[0]) continue;
      const catCandidate = CATEGORIAS_ORLA.find(
        (c) => c.toLowerCase() === (cols[2] || "").toLowerCase()
      );
      await handleSaveAmbulante({
        municipio_id: DEFAULT_MUNICIPIO_ID,
        nome_titular: cols[0],
        cpf: cols[1] || "000.000.000-00",
        categoria: catCandidate || "Água de Coco",
        balneario_permitido: cols[3] || "Centro",
        validade_licenca: cols[4] || "2027-03-31",
        token_qr: cols[5] || `QR-CSV-${Date.now().toString(36).toUpperCase()}-${i}`,
        licenca_mensal_ativa: (cols[6] || "true").toLowerCase() !== "false",
        vigilancia_sanitaria_ok: (cols[7] || "true").toLowerCase() !== "false",
        ajudante_1: cols[8] || undefined,
        ajudante_2: cols[9] || undefined,
      });
      imported++;
    }
    showToast(`${imported} ambulante(s) importado(s) do CSV!`);
    e.target.value = "";
  }

  const balnearios = useMemo(() => {
    const set = new Set(ambulantes.map((a) => a.balneario_permitido).filter(Boolean));
    return ["TODOS", ...Array.from(set)];
  }, [ambulantes]);

  const filteredAmbulantes = useMemo(() => {
    const term = searchTerm.toLowerCase();
    return ambulantes.filter((amb) => {
      const matchText =
        !term ||
        amb.nome_titular.toLowerCase().includes(term) ||
        amb.token_qr.toLowerCase().includes(term) ||
        amb.cpf.includes(term);
      const matchCat =
        categoriaFilter === "TODAS" || amb.categoria === categoriaFilter;
      const matchBal =
        balnearioFilter === "TODOS" || amb.balneario_permitido === balnearioFilter;
      return matchText && matchCat && matchBal;
    });
  }, [ambulantes, searchTerm, categoriaFilter, balnearioFilter]);

  const stats = useMemo(() => {
    const regulares = ambulantes.filter(isAmbulanteRegular).length;
    const vencidos = ambulantes.length - regulares;
    return { regulares, vencidos, abordagens: logs.length };
  }, [ambulantes, logs]);

  if (!isAuthenticated) {
    return (
      <div className="min-h-screen flex items-center justify-center p-4 bg-gradient-to-br from-orla-navy via-orla-teal to-cyan-800">
        <div className="w-full max-w-md bg-white rounded-3xl shadow-2xl overflow-hidden">
          <div className="p-8 pb-5 text-center border-b border-slate-100">
            <span className="inline-block px-3 py-1 rounded-full bg-amber-100 text-amber-900 text-xs font-bold mb-3">
              Prefeitura Municipal • {DEFAULT_MUNICIPIO_ID.toUpperCase()}
            </span>
            <h1 className="text-3xl font-extrabold text-orla-navy tracking-tight">
              Orla Digital
            </h1>
            <p className="text-sm text-slate-600 mt-1">
              Painel administrativo de ambulantes e fiscalização.
            </p>
          </div>

          <form onSubmit={handleLogin} className="p-8 pt-6 space-y-4">
            {!isFirebaseConfigured && (
              <div className="rounded-xl bg-amber-50 border border-amber-300 p-3 text-xs text-amber-950">
                <strong>Modo Demo Local:</strong> Variáveis <code>.env</code> do
                Firebase ainda não configuradas. Clique abaixo para explorar com
                dados de exemplo de Matinhos/PR.
              </div>
            )}
            {isFirebaseConfigured && (
              <>
                <div>
                  <label className="text-xs font-bold text-slate-700 block mb-1">
                    E-mail Institucional
                  </label>
                  <input
                    type="email"
                    required
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="fiscal@prefeitura.pr.gov.br"
                    className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-orla-navy focus:outline-none"
                  />
                </div>
                <div>
                  <label className="text-xs font-bold text-slate-700 block mb-1">
                    Senha
                  </label>
                  <input
                    type="password"
                    required
                    value={password}
                    onChange={(e) => setPassword(e.target.value)}
                    className="w-full rounded-xl border border-slate-300 px-3.5 py-2.5 text-sm focus:border-orla-navy focus:outline-none"
                  />
                </div>
              </>
            )}

            {authError && (
              <p className="text-xs text-red-700 font-semibold">{authError}</p>
            )}

            <button
              type="submit"
              className="w-full py-3 rounded-xl bg-orla-navy hover:bg-orla-teal text-white font-bold text-sm transition"
            >
              {isFirebaseConfigured
                ? "Entrar no Painel"
                : "Acessar em Modo Demo Local"}
            </button>
          </form>
        </div>
      </div>
    );
  }

  return (
    <div className="min-h-screen bg-orla-sand pb-16">
      {/* Header */}
      <header className="bg-orla-navy text-white shadow-md">
        <div className="max-w-7xl mx-auto px-4 sm:px-6 py-4 flex flex-wrap items-center justify-between gap-3">
          <div>
            <div className="text-[11px] font-bold uppercase tracking-widest text-amber-300">
              Prefeitura Municipal • {DEFAULT_MUNICIPIO_ID.toUpperCase()}
            </div>
            <h1 className="text-2xl font-extrabold tracking-tight">
              Orla Digital — Gestão e Auditoria
            </h1>
          </div>

          <div className="flex items-center gap-3">
            <span className="text-xs font-semibold px-3 py-1 rounded-full bg-white/15">
              {user ? user.email : "Modo Demo Local"}
            </span>
            <button
              onClick={() => {
                if (user && auth) signOut(auth);
                setDemoSession(false);
              }}
              className="px-3 py-1.5 rounded-lg bg-white/10 hover:bg-white/20 text-xs font-bold flex items-center gap-1.5"
            >
              <LogOut className="w-4 h-4" />
              Sair
            </button>
          </div>
        </div>
      </header>

      <main className="max-w-7xl mx-auto px-4 sm:px-6 mt-6 space-y-6">
        {toast && (
          <div className="rounded-xl bg-emerald-800 text-white px-4 py-3 text-sm font-semibold shadow-lg">
            {toast}
          </div>
        )}

        {/* KPI Cards */}
        <section className="grid grid-cols-1 sm:grid-cols-3 gap-4">
          <KpiCard
            title="Ambulantes Regulares"
            value={stats.regulares}
            icon={<CheckCircle2 className="w-6 h-6 text-emerald-700" />}
            accent="border-emerald-600"
          />
          <KpiCard
            title="Vencidos / Pendentes"
            value={stats.vencidos}
            icon={<AlertTriangle className="w-6 h-6 text-red-700" />}
            accent="border-red-600"
          />
          <KpiCard
            title="Abordagens de Fiscalização"
            value={stats.abordagens}
            icon={<ClipboardCheck className="w-6 h-6 text-orla-navy" />}
            accent="border-orla-navy"
          />
        </section>

        {/* Gestão de Ambulantes Card */}
        <section className="bg-white rounded-2xl shadow-sm border border-slate-200 overflow-hidden">
          <div className="p-5 border-b border-slate-200 flex flex-wrap items-center justify-between gap-3">
            <div>
              <h2 className="text-lg font-extrabold text-orla-navy">
                Gestão de Ambulantes ({filteredAmbulantes.length})
              </h2>
              <p className="text-xs text-slate-600">
                Use os botões rápidos para ativar/desativar licença mensal e
                aprovação da Vigilância Sanitária em 1 clique.
              </p>
            </div>

            <div className="flex flex-wrap gap-2">
              <input
                ref={csvInputRef}
                type="file"
                accept=".csv,text/csv"
                onChange={handleCsvUpload}
                className="hidden"
              />
              <button
                onClick={() => csvInputRef.current?.click()}
                className="px-3.5 py-2 rounded-lg border border-slate-300 text-slate-800 text-xs font-bold hover:bg-slate-50 flex items-center gap-1.5"
              >
                <Upload className="w-4 h-4" />
                Importar CSV
              </button>
              <button
                onClick={() => {
                  setEditing(null);
                  setFormOpen(true);
                }}
                className="px-4 py-2 rounded-lg bg-orla-navy hover:bg-orla-teal text-white text-xs font-bold flex items-center gap-1.5 transition"
              >
                <Plus className="w-4 h-4" />
                Novo Ambulante
              </button>
            </div>
          </div>

          {/* Filters */}
          <div className="p-4 bg-slate-50 border-b border-slate-200 grid grid-cols-1 sm:grid-cols-3 gap-3">
            <div className="relative">
              <Search className="w-4 h-4 text-slate-400 absolute left-3 top-2.5" />
              <input
                value={searchTerm}
                onChange={(e) => setSearchTerm(e.target.value)}
                placeholder="Buscar por nome, CPF ou token QR..."
                className="w-full pl-9 pr-3 py-2 rounded-lg border border-slate-300 text-sm bg-white focus:border-orla-navy focus:outline-none"
              />
            </div>

            <select
              value={categoriaFilter}
              onChange={(e) => setCategoriaFilter(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              <option value="TODAS">Todas as categorias</option>
              {CATEGORIAS_ORLA.map((cat) => (
                <option key={cat} value={cat}>
                  {cat}
                </option>
              ))}
            </select>

            <select
              value={balnearioFilter}
              onChange={(e) => setBalnearioFilter(e.target.value)}
              className="rounded-lg border border-slate-300 px-3 py-2 text-sm bg-white"
            >
              {balnearios.map((b) => (
                <option key={b} value={b}>
                  {b === "TODOS" ? "Todos os balneários" : b}
                </option>
              ))}
            </select>
          </div>

          {/* Table */}
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase tracking-wider">
                <tr>
                  <th className="px-4 py-3">Ambulante / Token</th>
                  <th className="px-4 py-3">Categoria & Setor</th>
                  <th className="px-4 py-3">Validade</th>
                  <th className="px-4 py-3">Licença do Mês Paga</th>
                  <th className="px-4 py-3">Vigilância Sanitária</th>
                  <th className="px-4 py-3 text-right">Ações</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {filteredAmbulantes.map((amb) => (
                  <tr key={amb.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <div className="font-bold text-slate-900">
                        {amb.nome_titular}
                      </div>
                      <div className="text-xs font-mono text-slate-500">
                        {amb.token_qr} • {maskCpf(amb.cpf)}
                      </div>
                    </td>
                    <td className="px-4 py-3">
                      <div className="font-semibold text-slate-800">
                        {amb.categoria}
                      </div>
                      <div className="text-xs text-slate-500">
                        {amb.balneario_permitido}
                      </div>
                    </td>
                    <td className="px-4 py-3 font-mono text-xs font-bold">
                      {amb.validade_licenca}
                    </td>
                    <td className="px-4 py-3">
                      <button
                        onClick={() =>
                          handleQuickToggle(amb, "licenca_mensal_ativa")
                        }
                        className={`px-3 py-1.5 rounded-full text-xs font-bold transition ${
                          amb.licenca_mensal_ativa
                            ? "bg-emerald-100 text-emerald-800 hover:bg-emerald-200"
                            : "bg-red-100 text-red-800 hover:bg-red-200"
                        }`}
                      >
                        {amb.licenca_mensal_ativa ? "ATIVA (Paga)" : "PENDENTE"}
                      </button>
                    </td>
                    <td className="px-4 py-3">
                      <button
                        onClick={() =>
                          handleQuickToggle(amb, "vigilancia_sanitaria_ok")
                        }
                        className={`px-3 py-1.5 rounded-full text-xs font-bold inline-flex items-center gap-1 transition ${
                          amb.vigilancia_sanitaria_ok
                            ? "bg-emerald-100 text-emerald-800 hover:bg-emerald-200"
                            : "bg-amber-100 text-amber-900 hover:bg-amber-200"
                        }`}
                      >
                        <ShieldCheck className="w-3.5 h-3.5" />
                        {amb.vigilancia_sanitaria_ok
                          ? "APROVADA"
                          : "PENDENTE"}
                      </button>
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-1.5">
                        <button
                          onClick={() => setBadgeTarget(amb)}
                          title="Gerar Crachá / PDF"
                          className="p-2 rounded-lg bg-orla-navy text-white hover:bg-orla-teal transition"
                        >
                          <QrCode className="w-4 h-4" />
                        </button>
                        <button
                          onClick={() => {
                            setEditing(amb);
                            setFormOpen(true);
                          }}
                          title="Editar"
                          className="p-2 rounded-lg border border-slate-300 text-slate-700 hover:bg-slate-100"
                        >
                          <Edit3 className="w-4 h-4" />
                        </button>
                        <button
                          onClick={() => handleDelete(amb)}
                          title="Excluir"
                          className="p-2 rounded-lg border border-red-200 text-red-700 hover:bg-red-50"
                        >
                          <Trash2 className="w-4 h-4" />
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>

        {/* Recent Inspection Logs + OpenStreetMap / Leaflet Map */}
        <section className="bg-white rounded-2xl shadow-sm border border-slate-200 overflow-hidden">
          <div className="p-5 border-b border-slate-200">
            <h2 className="text-lg font-extrabold text-orla-navy">
              Mapa OpenStreetMap & Logs de Fiscalização ({logs.length})
            </h2>
            <p className="text-xs text-slate-600">
              Abordagens plotadas com Leaflet.js e coordenadas GPS reais (Verde =
              Regular, Laranja = Advertência, Vermelho = Irregular).
            </p>
          </div>
          <div className="p-4 bg-slate-50 border-b border-slate-200">
            <OrlaLeafletMap logs={logs} />
          </div>
          <div className="overflow-x-auto">
            <table className="w-full text-left text-sm">
              <thead className="bg-slate-100 text-slate-700 text-xs uppercase tracking-wider">
                <tr>
                  <th className="px-4 py-3">Status</th>
                  <th className="px-4 py-3">Token QR</th>
                  <th className="px-4 py-3">Observação</th>
                  <th className="px-4 py-3">Data/Hora</th>
                  <th className="px-4 py-3 text-right">Coordenadas GPS</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-slate-200">
                {logs.map((log) => (
                  <tr key={log.id} className="hover:bg-slate-50">
                    <td className="px-4 py-3">
                      <span
                        className={`px-2.5 py-1 rounded-md text-xs font-bold text-white ${
                          log.status === "REGULAR"
                            ? "bg-emerald-700"
                            : log.status === "ADVERTENCIA"
                              ? "bg-amber-600"
                              : "bg-red-700"
                        }`}
                      >
                        {log.status}
                      </span>
                    </td>
                    <td className="px-4 py-3 font-mono font-bold text-xs">
                      {log.token_qr}
                    </td>
                    <td className="px-4 py-3 text-slate-700">
                      {log.observacao || "—"}
                    </td>
                    <td className="px-4 py-3 text-xs text-slate-500">
                      {new Date(log.criado_em).toLocaleString("pt-BR")}
                    </td>
                    <td className="px-4 py-3 text-right">
                      <a
                        href={`https://www.google.com/maps?q=${log.lat},${log.lng}`}
                        target="_blank"
                        rel="noopener noreferrer"
                        className="inline-flex items-center gap-1 text-xs font-bold text-orla-navy hover:text-orla-teal underline"
                      >
                        {log.lat.toFixed(4)}, {log.lng.toFixed(4)}
                        <ExternalLink className="w-3.5 h-3.5" />
                      </a>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      </main>

      {badgeTarget && (
        <BadgePrintModal
          ambulante={badgeTarget}
          onClose={() => setBadgeTarget(null)}
        />
      )}

      {formOpen && (
        <AmbulanteFormModal
          initial={editing}
          onSave={handleSaveAmbulante}
          onClose={() => {
            setFormOpen(false);
            setEditing(null);
          }}
        />
      )}
    </div>
  );
}

function KpiCard({
  title,
  value,
  icon,
  accent,
}: {
  title: string;
  value: number;
  icon: React.ReactNode;
  accent: string;
}) {
  return (
    <div
      className={`bg-white rounded-2xl p-5 border-l-4 ${accent} shadow-sm flex items-center justify-between`}
    >
      <div>
        <div className="text-xs font-bold uppercase tracking-wider text-slate-500">
          {title}
        </div>
        <div className="text-3xl font-extrabold text-slate-900 mt-1">
          {value}
        </div>
      </div>
      <div className="p-3 rounded-xl bg-slate-50">{icon}</div>
    </div>
  );
}
