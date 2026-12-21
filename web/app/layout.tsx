import type { Metadata } from "next";
import "./globals.css";

export const metadata: Metadata = {
  title: "Orla Digital — Painel da Prefeitura",
  description:
    "Gestão de ambulantes licenciados, crachás QR Code em PDF, importação CSV e auditoria de fiscalização na orla.",
};

export default function RootLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <html lang="pt-BR">
      <body className="antialiased min-h-screen">{children}</body>
    </html>
  );
}
