# Orla Digital — Monorepo Completo

Plataforma municipal de alto contraste para gestão de ambulantes na orla, pedidos de veranistas na areia, mapa de calor de demanda em tempo real e fiscalização offline-first.

## Estrutura do Monorepo

- **`/` (`app/`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/`)**: App Android nativo em **Kotlin + Jetpack Compose (Material 3)** mantido na raiz para compatibilidade direta com o Streaming Emulator do AI Studio.
  - Tema claro de **alto contraste** para leitura sob sol forte (`Outfit`, `Plus Jakarta Sans`, `JetBrains Mono`).
  - **Perfil 1 — Veranista**: Grade de 1 toque (Milho Verde, Pastel, Queijo Coalho, Água de Coco, Picolé/Açaí, Cadeira/Guarda-sol), referência opcional, GPS, cooldown local de **15 minutos** e leitor público de QR Code (apenas nome fantasia, setor e selo da Vigilância Sanitária).
  - **Perfil 2 — Ambulante Regularizado**: Mapa de calor interativo de **Matinhos/PR (`-25.8185, -48.5322`)** agrupando pings dos últimos **20 minutos** em células de **~80m** (Amarelo = 1, Laranja = 2–3, Vermelho = 4+) e **Carteirinha Digital** com QR Code offline via ZXing.
  - **Perfil 3 — Fiscal Municipal (Offline-First)**: Cache local em **Room**, scanner **CameraX + Google ML Kit Barcode Scanning** com **TELA VERDE (Regular)** / **TELA VERMELHA (Irregular)**, CPF mascarado e fila de sincronização GPS em background com **WorkManager**.
  - Botão discreto **"Popular Dados Demo"** na tela inicial que cria 2 ambulantes (1 regular, 1 vencido) e 3 pings em Matinhos/PR no Room e no Firestore.
- **`/web`**: Painel Administrativo da Prefeitura em **Next.js (App Router) + TypeScript + Tailwind CSS + Firebase**.
  - Login Firebase Auth (Email/Senha) + **Modo Demo Local** automático quando `.env` não estiver preenchido.
  - CRUD completo de ambulantes, busca, filtros por balneário/categoria e **toggles rápidos de 1 clique** (*Licença do Mês Paga* e *Vigilância Sanitária Aprovada*).
  - Importação em lote via **CSV** (`nome_titular,cpf,categoria,balneario_permitido,validade_licenca,token_qr,licenca_mensal_ativa,vigilancia_sanitaria_ok,ajudante_1,ajudante_2`).
  - Gerador de **Crachá / Adesivo QR Code em PDF** (`qrcode` + impressão nativa `@media print`).
  - Cards de visão geral e tabela de `logs_fiscalizacao` com links diretos para o Google Maps.
- **`/firebase`**: `firestore.rules` (isolamento multi-tenant por `municipio_id` e validação de esquema zero-trust) e `firestore.indexes.json`.
- **`/.github/workflows/android-debug-release.yml`**: Pipeline CI/CD que compila `assembleDebug`, renomeia para `orla-digital-debug-${{ github.run_number }}.apk` e publica em **GitHub Releases**.

---

## Modelo de Dados Compartilhado (Firestore)

| Coleção | Campos |
|---|---|
| `ambulantes` | `municipio_id`, `token_qr`, `nome_titular`, `cpf`, `categoria`, `balneario_permitido`, `licenca_mensal_ativa`, `validade_licenca`, `vigilancia_sanitaria_ok`, `ajudante_1`, `ajudante_2`, `owner_uid`, `atualizado_em` |
| `pings_demanda` | `municipio_id`, `categoria`, `referencia`, `lat`, `lng`, `user_uid`, `criado_em_ms`, `criado_em` |
| `logs_fiscalizacao` | `municipio_id`, `ambulante_id`, `token_qr`, `fiscal_uid`, `status` (`REGULAR` \| `ADVERTENCIA` \| `IRREGULAR`), `observacao`, `lat`, `lng`, `criado_em` |

---

## Como Configurar Chaves e Deploy

### 1. Firebase Console (Opcional para provedores extras)
No ambiente do AI Studio, o backend provisionou o **Cloud Firestore Enterprise** e o **Firebase Auth (Google Sign-In)**.
- Para usar **Email/Senha** no painel `/web`, habilite *Email/Password* em **Firebase Console → Authentication → Sign-in method**.
- Para uso opcional de **Anonymous Auth** no app nativo fora do AI Studio, habilite *Anonymous* no mesmo painel (neste repositório o app usa Google Sign-In via Jetpack Credential Manager + Room offline-first).
- Publique as regras e índices:
  ```bash
  firebase deploy --only firestore:rules,firestore:indexes
  ```

### 2. GitHub Actions (APK de Debug nas Releases)
1. Em **GitHub → Settings → Secrets and variables → Actions**, adicione o secret:
   - `GOOGLE_SERVICES_JSON`: conteúdo completo do arquivo `app/google-services.json`.
2. Se o secret não estiver preenchido, o workflow usa automaticamente um fallback mock para **nunca quebrar o build**.
3. Dispare em um `push` na branch `main` ou manualmente em **Actions → Android Debug Release APK → Run workflow**.

### 3. Deploy do Painel `/web` na Vercel
1. Importe o repositório na **Vercel**.
2. Configure **Root Directory** = `web`.
3. Adicione as variáveis de ambiente listadas em `web/.env.example`:
   - `NEXT_PUBLIC_FIREBASE_API_KEY`
   - `NEXT_PUBLIC_FIREBASE_AUTH_DOMAIN`
   - `NEXT_PUBLIC_FIREBASE_PROJECT_ID`
   - `NEXT_PUBLIC_FIREBASE_STORAGE_BUCKET`
   - `NEXT_PUBLIC_FIREBASE_MESSAGING_SENDER_ID`
   - `NEXT_PUBLIC_FIREBASE_APP_ID`
   - `NEXT_PUBLIC_FIRESTORE_DATABASE_ID`
   - `NEXT_PUBLIC_DEFAULT_MUNICIPIO_ID=matinhos-pr`
4. Clique em **Deploy**. Sem as variáveis, o painel inicia automaticamente em **Modo Demo Local**.
