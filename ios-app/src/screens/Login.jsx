import React, { useState } from 'react';
import { makeApi, normalizeServer } from '../lib/xtream.js';

/** Cadastro da lista Xtream Codes. Nada vem pré-preenchido: os dados ficam só no aparelho. */
export default function Login({ onDone, initial }) {
  const [server, setServer] = useState(initial?.server || '');
  const [user, setUser] = useState(initial?.user || '');
  const [pass, setPass] = useState(initial?.pass || '');
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');

  const submit = async (e) => {
    e.preventDefault();
    setErr('');
    const acc = { server: normalizeServer(server), user: user.trim(), pass: pass.trim() };
    if (!acc.server || !acc.user || !acc.pass) return setErr('Preencha servidor, usuário e senha.');
    setBusy(true);
    try {
      const info = await makeApi(acc).login();
      const ui = info.user_info || {};
      onDone({
        ...acc,
        exp: Number(ui.exp_date) || 0,
        maxConn: Number(ui.max_connections) || 0,
        status: ui.status || '',
      });
    } catch (e2) {
      setErr(e2.message || String(e2));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="login">
      <div className="ambient" />
      <form className="login-card glass-strong" onSubmit={submit}>
        <div className="eyebrow">Holos TV</div>
        <h1>Entre na sua lista</h1>
        <p className="muted">Dados de acesso Xtream Codes fornecidos pelo seu provedor.</p>
        <label>
          Servidor
          <input
            value={server}
            onChange={(e) => setServer(e.target.value)}
            placeholder="http://servidor.com:8080"
            autoCapitalize="none"
            autoCorrect="off"
            inputMode="url"
          />
        </label>
        <label>
          Usuário
          <input value={user} onChange={(e) => setUser(e.target.value)} autoCapitalize="none" autoCorrect="off" />
        </label>
        <label>
          Senha
          <input value={pass} onChange={(e) => setPass(e.target.value)} type="password" autoCapitalize="none" />
        </label>
        {err && <div className="err-box">{err}</div>}
        <button className="pill primary big" disabled={busy}>
          {busy ? 'Conectando…' : 'Entrar'}
        </button>
      </form>
    </div>
  );
}
