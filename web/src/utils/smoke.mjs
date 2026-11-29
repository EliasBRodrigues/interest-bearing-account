import assert from "node:assert/strict";
const base = process.env.API_URL || "http://localhost:8081";
async function request(path, method = "GET", body, token) {
  const response = await fetch(base + path, {
    method,
    headers: {
      ...(body ? { "Content-Type": "application/json" } : {}),
      ...(token ? { Authorization: "Bearer " + token } : {}),
    },
    ...(body ? { body: JSON.stringify(body) } : {}),
  });
  return { status: response.status, body: await response.json() };
}
let ready = false;
for (let i = 0; i < 60; i++) {
  try {
    const r = await request("/actuator/health");
    if (r.status === 200) {
      ready = true;
      break;
    }
  } catch {}
  await new Promise((r) => setTimeout(r, 1000));
}
assert.ok(ready, "A API não ficou pronta em 60 segundos");
const created = await request("/contas", "POST", {
  titular: "Teste HTTP",
  senha: "segredo123",
});
assert.equal(created.status, 201);
assert.equal(created.body.token, undefined);
const login = await request("/auth/login", "POST", {
  numero: created.body.numero,
  senha: "segredo123",
});
assert.equal(login.status, 200);
const token = login.body.token,
  prefix = "/contas/" + created.body.id;
assert.equal((await request(prefix + "/saldo")).status, 401);
assert.equal(
  (await request("/contas/outra/saldo", "GET", undefined, token)).status,
  403,
);
assert.equal(
  (await request(prefix + "/depositos", "POST", { valor: "1000.00" }, token))
    .status,
  201,
);
assert.equal(
  (await request(prefix + "/depositos", "POST", { valor: "1.001" }, token)).body
    .codigo,
  "VALOR_INVALIDO",
);
assert.equal(
  (await request("/taxa", "PUT", { taxaDiaria: "0.0003" })).status,
  200,
);
const now = new Date();
now.setUTCDate(now.getUTCDate() - 10);
let date;
for (let i = 0; i < 3660; i++) {
  const candidate = now.toISOString().slice(0, 10);
  if ((await request("/fechamentos/" + candidate)).status === 404) {
    date = candidate;
    break;
  }
  now.setUTCDate(now.getUTCDate() - 1);
}
assert.ok(
  date,
  "Não foi encontrada uma data ainda não fechada no banco de demonstração",
);
const closing = await request("/fechamentos?data=" + date, "POST");
assert.equal(closing.status, 200);
assert.equal(closing.body.status, "CONCLUIDO");
assert.equal(
  (await request(prefix + "/saldo", "GET", undefined, token)).body.saldo,
  "1000.30",
);
assert.deepEqual(
  (await request("/fechamentos?data=" + date, "POST")).body,
  closing.body,
);
assert.equal(
  (await request(prefix + "/saldo", "GET", undefined, token)).body.saldo,
  "1000.30",
);
assert.equal(
  (await request(prefix + "/saques", "POST", { valor: "500.00" }, token))
    .status,
  201,
);
assert.equal(
  (await request(prefix + "/saldo", "GET", undefined, token)).body.saldo,
  "500.30",
);
const statement = await request(
  prefix + "/extrato?page=0&size=2",
  "GET",
  undefined,
  token,
);
assert.equal(statement.body.totalElements, 3);
assert.equal(statement.body.content.length, 2);
console.log(
  "Smoke HTTP aprovado: cadastro, login, acesso, depósito, juros, repetição, saque e extrato.",
);