const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const FISCAL_UID = "fiscal_alice_123";
const VERANISTA_UID = "veranista_bob_456";
const MUNICIPIO_ID = "matinhos-pr";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function validAmbulante(ownerUid) {
  return {
    municipio_id: MUNICIPIO_ID,
    token_qr: "QR-MAT-101",
    nome_titular: "Carlos Eduardo Mendes",
    cpf: "123.456.789-01",
    categoria: "Água de Coco",
    balneario_permitido: "Caiobá",
    licenca_mensal_ativa: true,
    validade_licenca: "2027-03-31",
    vigilancia_sanitaria_ok: true,
    ajudante_1: "Mariana Mendes",
    owner_uid: ownerUid,
    atualizado_em: new Date(Date.now() - 2000),
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("ambulantes").where("municipio_id", "==", MUNICIPIO_ID).get());
  await assertFails(db.collection("pings_demanda").where("municipio_id", "==", MUNICIPIO_ID).get());
  await assertFails(db.collection("logs_fiscalizacao").where("fiscal_uid", "==", FISCAL_UID).get());
  await assertFails(db.collection("ambulantes").doc("amb_1").set(validAmbulante(FISCAL_UID)));
});

test("Ambulante create, filtered list, partial update, and cross-user mutation denial", async () => {
  const fiscalDb = testEnv.authenticatedContext(FISCAL_UID).firestore();
  const otherDb = testEnv.authenticatedContext(VERANISTA_UID).firestore();

  // Valid create (no redundant @DocumentId `id` field)
  await assertSucceeds(
    fiscalDb.collection("ambulantes").doc("amb_101").set(validAmbulante(FISCAL_UID))
  );

  // Reject unexpected extra `id` field
  await assertFails(
    fiscalDb.collection("ambulantes").doc("amb_bad").set({
      ...validAmbulante(FISCAL_UID),
      id: "amb_bad",
    })
  );

  // Filtered query matches rule
  await assertSucceeds(
    fiscalDb.collection("ambulantes").where("municipio_id", "==", MUNICIPIO_ID).get()
  );

  // Unfiltered query must fail
  await assertFails(fiscalDb.collection("ambulantes").get());

  // Owner partial update succeeds
  await assertSucceeds(
    fiscalDb.collection("ambulantes").doc("amb_101").update({
      licenca_mensal_ativa: false,
      atualizado_em: new Date(Date.now() - 1000),
    })
  );

  // Cross-user update and delete denied
  await assertFails(
    otherDb.collection("ambulantes").doc("amb_101").update({
      licenca_mensal_ativa: true,
      atualizado_em: new Date(Date.now() - 1000),
    })
  );
  await assertFails(otherDb.collection("ambulantes").doc("amb_101").delete());

  // Future timestamp rejected
  await assertFails(
    fiscalDb.collection("ambulantes").doc("amb_future").set({
      ...validAmbulante(FISCAL_UID),
      atualizado_em: new Date(Date.now() + 60000),
    })
  );
});

test("Ping de Demanda create validation and filtered query", async () => {
  const veranistaDb = testEnv.authenticatedContext(VERANISTA_UID).firestore();

  await assertSucceeds(
    veranistaDb.collection("pings_demanda").doc("ping_1").set({
      municipio_id: MUNICIPIO_ID,
      categoria: "Milho Verde",
      referencia: "Guarda-sol azul perto da guarita 3",
      lat: -25.8185,
      lng: -48.5322,
      user_uid: VERANISTA_UID,
      criado_em_ms: Date.now() - 2000,
      criado_em: new Date(Date.now() - 2000),
    })
  );

  // Invalid category rejected
  await assertFails(
    veranistaDb.collection("pings_demanda").doc("ping_bad").set({
      municipio_id: MUNICIPIO_ID,
      categoria: "Categoria Invalida",
      lat: -25.8185,
      lng: -48.5322,
      user_uid: VERANISTA_UID,
      criado_em_ms: Date.now() - 2000,
      criado_em: new Date(Date.now() - 2000),
    })
  );

  // Spoofed user_uid rejected
  await assertFails(
    veranistaDb.collection("pings_demanda").doc("ping_spoof").set({
      municipio_id: MUNICIPIO_ID,
      categoria: "Pastel",
      lat: -25.8185,
      lng: -48.5322,
      user_uid: FISCAL_UID,
      criado_em_ms: Date.now() - 2000,
      criado_em: new Date(Date.now() - 2000),
    })
  );

  await assertSucceeds(
    veranistaDb.collection("pings_demanda").where("municipio_id", "==", MUNICIPIO_ID).get()
  );
  await assertFails(veranistaDb.collection("pings_demanda").get());
});

test("Logs de Fiscalização isolation and immutability", async () => {
  const fiscalDb = testEnv.authenticatedContext(FISCAL_UID).firestore();
  const otherDb = testEnv.authenticatedContext(VERANISTA_UID).firestore();

  await assertSucceeds(
    fiscalDb.collection("logs_fiscalizacao").doc("log_1").set({
      municipio_id: MUNICIPIO_ID,
      ambulante_id: "amb_101",
      token_qr: "QR-MAT-101",
      fiscal_uid: FISCAL_UID,
      status: "REGULAR",
      observacao: "Crachá conferido e isopor higienizado.",
      lat: -25.8185,
      lng: -48.5322,
      criado_em: new Date(Date.now() - 2000),
    })
  );

  // Cross-user read denied
  await assertFails(otherDb.collection("logs_fiscalizacao").doc("log_1").get());
  await assertFails(otherDb.collection("logs_fiscalizacao").where("fiscal_uid", "==", FISCAL_UID).get());

  // Fiscal filtered query succeeds
  await assertSucceeds(
    fiscalDb.collection("logs_fiscalizacao").where("fiscal_uid", "==", FISCAL_UID).get()
  );

  // Cannot mutate status after creation
  await assertFails(
    fiscalDb.collection("logs_fiscalizacao").doc("log_1").update({
      status: "IRREGULAR",
    })
  );

  // Can amend observacao only
  await assertSucceeds(
    fiscalDb.collection("logs_fiscalizacao").doc("log_1").update({
      observacao: "Atualizado: ajudante apresentou documento.",
    })
  );

  // Delete forbidden for non-admin
  await assertFails(fiscalDb.collection("logs_fiscalizacao").doc("log_1").delete());
});
