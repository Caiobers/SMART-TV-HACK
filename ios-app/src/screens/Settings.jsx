import React, { useEffect, useState } from 'react';
import { Pill } from '../components/ui.jsx';
import { capabilities, isNativeIOS } from '../lib/player.js';

function Row({ label, hint, children }) {
  return (
    <div className="set-row">
      <div>
        <div className="set-label">{label}</div>
        {hint && <div className="muted small">{hint}</div>}
      </div>
      <div className="row-gap wrap">{children}</div>
    </div>
  );
}

export default function Settings({ ctx }) {
  const { account, prefs, setPrefs, cat } = ctx;
  const [caps, setCaps] = useState(null);
  useEffect(() => {
    capabilities().then(setCaps);
  }, []);
  const set = (k, v) => setPrefs({ ...prefs, [k]: v });
  const exp = account.exp ? new Date(account.exp * 1000).toLocaleDateString('pt-BR') : '—';

  return (
    <div className="page settings">
      <h1>Ajustes</h1>

      <section className="set-group glass">
        <h3>Conta</h3>
        <Row label="Servidor" hint={account.server}>
          <span className="muted">Usuário {account.user}</span>
        </Row>
        <Row label="Validade" hint={account.maxConn ? `${account.maxConn} telas simultâneas` : ''}>
          <span className="muted">{exp}</span>
        </Row>
        <Row
          label="Lista"
          hint={cat ? `${cat.live.length} canais · ${cat.movie.length} filmes · ${cat.series.length} séries · atualizada ${new Date(cat.at).toLocaleString('pt-BR')}` : ''}
        >
          <Pill onClick={() => ctx.refresh(true)}>{ctx.loading ? ctx.loading + '…' : 'Atualizar agora'}</Pill>
        </Row>
        <Row label="Sair da conta" hint="Apaga o servidor e a senha deste aparelho.">
          <Pill onClick={() => confirm('Sair desta lista?') && ctx.logout()}>Sair</Pill>
        </Row>
      </section>

      <section className="set-group glass">
        <h3>Reprodução</h3>
        <Row
          label="Player"
          hint="Nativo (AVPlayer) é o mais estável no iPhone, com PiP e AirPlay. Web usa hls.js / mpegts.js."
        >
          <Pill on={prefs.engine === 'native'} onClick={() => set('engine', 'native')}>
            Nativo
          </Pill>
          <Pill on={prefs.engine === 'web'} onClick={() => set('engine', 'web')}>
            Web
          </Pill>
        </Row>
        <Row label="Formato da TV ao vivo" hint="HLS (.m3u8) toca nativo no iOS. MPEG-TS (.ts) só pelo player web com MediaSource.">
          <Pill on={prefs.liveFormat === 'm3u8'} onClick={() => set('liveFormat', 'm3u8')}>
            HLS .m3u8
          </Pill>
          <Pill on={prefs.liveFormat === 'ts'} onClick={() => set('liveFormat', 'ts')}>
            MPEG-TS .ts
          </Pill>
        </Row>
        {caps && (
          <Row label="Este aparelho" hint="O que o WebView deste aparelho oferece.">
            <span className="muted small">
              {isNativeIOS() ? 'App iOS' : 'Navegador'} · HLS nativo {caps.nativeHls ? 'sim' : 'não'} · MediaSource{' '}
              {caps.mse ? 'sim' : 'não'} · ManagedMediaSource {caps.mms ? 'sim' : 'não'}
            </span>
          </Row>
        )}
      </section>

      <section className="set-group glass">
        <h3>Pessoas e conteúdo</h3>
        <Row label="Trocar pessoa" hint={`Assistindo como ${ctx.person.name}`}>
          <Pill onClick={ctx.switchPerson}>Quem está assistindo?</Pill>
        </Row>
        <Row label="Esconder categorias adultas" hint="Some com categorias +18 de todas as abas.">
          <Pill on={prefs.hideAdult} onClick={() => set('hideAdult', true)}>
            Esconder
          </Pill>
          <Pill on={!prefs.hideAdult} onClick={() => set('hideAdult', false)}>
            Mostrar
          </Pill>
        </Row>
        <Row label="Limpar histórico" hint={`Continuar Assistindo e Já Assistidos de ${ctx.person.name}`}>
          <Pill
            onClick={() =>
              confirm('Apagar o histórico desta pessoa?') &&
              ctx.update((d) => {
                d.history = {};
                return d;
              })
            }
          >
            Limpar
          </Pill>
        </Row>
      </section>
      <p className="muted small center">Holos TV para iPhone e iPad · versão 0.1</p>
    </div>
  );
}
