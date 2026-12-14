import React, { useState } from 'react';
import {
  Smartphone,
  Monitor,
  Wifi,
  Gamepad2,
  ExternalLink,
  CheckCircle2,
  AlertCircle,
  Zap,
  Sparkles,
} from 'lucide-react';

export const MobilePlaySection = () => {
  const [method, setMethod] = useState('steam');

  const steamSteps = [
    {
      num: '01',
      title: 'Añade WolfTeam en tu PC',
      desc: 'Abre Steam en tu PC (gratis), ve a "Productos" → "Añadir un juego que no es de Steam" y selecciona WolfTeam Latam.exe.',
      tip: 'Ruta habitual: %LOCALAPPDATA%\\Programs\\WolfTeam Latam\\WolfTeam Latam.exe',
    },
    {
      num: '02',
      title: 'Instala Steam Link en tu celular',
      desc: 'Descarga gratis la app oficial Steam Link en Android (Play Store) o iPhone (App Store) y vincula tu PC con el código de 4 dígitos.',
      tip: 'Funciona en WiFi local y también fuera de casa por 4G/5G sin abrir puertos.',
    },
    {
      num: '03',
      title: 'Activa controles táctiles o mando',
      desc: 'Inicia WolfTeam Latam desde el celular. Usa el editor táctil integrado de Steam Link con la distribución recomendada de abajo o conecta un mando Bluetooth.',
      tip: 'Consejo: pon WolfTeam en modo pantalla completa o 1280×720 para máxima fluidez.',
    },
  ];

  const moonlightSteps = [
    {
      num: '01',
      title: 'Instala Sunshine en tu PC',
      desc: 'Descarga e instala Sunshine (host gratuito y open-source) en tu PC Windows. Se ejecuta en segundo plano con consumo mínimo.',
      tip: 'En el panel local de Sunshine agrega "WolfTeam Latam.exe" o usa Escritorio.',
    },
    {
      num: '02',
      title: 'Instala Moonlight en tu celular',
      desc: 'Descarga Moonlight Game Streaming en Android o iOS, conecta con el PIN de 4 dígitos y ajusta 720p / 60 FPS para latencia mínima.',
      tip: 'Ideal para jugar en el mismo WiFi (5 GHz recomendado).',
    },
    {
      num: '03',
      title: 'Juega con mando o teclado/mouse',
      desc: 'Conecta un mando Bluetooth, controles táctiles o un adaptador OTG con mouse y teclado para jugar a 60 FPS sin pérdida de respuesta.',
      tip: 'Para jugar fuera de casa con Moonlight puedes usar Tailscale (gratis).',
    },
  ];

  const touchMap = [
    { key: 'WASD', action: 'Mover personaje (Joystick izquierdo)', accent: '#00f0ff' },
    { key: 'PANTALLA', action: 'Apuntar y girar cámara (Trackpad derecho)', accent: '#38bdf8' },
    { key: 'CLIC IZQ.', action: 'Disparar / Garra básica', accent: '#60a5fa' },
    { key: 'CLIC DER.', action: 'Mira / Ataque especial de Lobo', accent: '#60a5fa' },
    { key: 'TECLA 3', action: 'Transformarse Humano ↔ Lobo', accent: '#f59e0b' },
    { key: 'ESPACIO', action: 'Saltar / Escalar paredes (Lobo)', accent: '#34d399' },
    { key: 'R / Q', action: 'Recargar arma / Cambio rápido', accent: '#a78bfa' },
    { key: 'SHIFT', action: 'Caminar en sigilo / Correr', accent: '#94a3b8' },
  ];

  const activeSteps = method === 'steam' ? steamSteps : moonlightSteps;

  return (
    <section id="jugar-en-celular" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>MODO REMOTO · ANDROID &amp; iOS</span>
          </div>
          <h2 className="section-title">
            JUEGA DESDE TU <span className="text-gradient-blue">CELULAR</span>
          </h2>
          <p className="section-description">
            Transmite WolfTeam LATAM a 60 FPS desde tu PC Windows hacia tu Android o iPhone con controles táctiles o mando Bluetooth, sin emuladores ni errores de compatibilidad.
          </p>
        </div>

        {/* Method Selector Tabs */}
        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            justifyContent: 'center',
            gap: '12px',
            marginBottom: '34px',
          }}
        >
          <button
            type="button"
            onClick={() => setMethod('steam')}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '10px',
              padding: '13px 24px',
              borderRadius: '10px',
              cursor: 'pointer',
              fontFamily: 'var(--font-tactical)',
              fontSize: '0.96rem',
              fontWeight: 800,
              letterSpacing: '0.07em',
              transition: 'all 0.2s ease',
              background: method === 'steam' ? 'rgba(0, 102, 255, 0.24)' : 'rgba(9, 14, 26, 0.8)',
              border: method === 'steam' ? '1px solid var(--blue-neon)' : '1px solid rgba(255,255,255,0.12)',
              color: method === 'steam' ? '#ffffff' : 'var(--text-secondary)',
              boxShadow: method === 'steam' ? '0 0 24px rgba(0, 240, 255, 0.22)' : 'none',
            }}
          >
            <Sparkles size={17} color="var(--blue-neon)" />
            <span>OPCIÓN 1: STEAM LINK (RECOMENDADA)</span>
          </button>

          <button
            type="button"
            onClick={() => setMethod('moonlight')}
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '10px',
              padding: '13px 24px',
              borderRadius: '10px',
              cursor: 'pointer',
              fontFamily: 'var(--font-tactical)',
              fontSize: '0.96rem',
              fontWeight: 800,
              letterSpacing: '0.07em',
              transition: 'all 0.2s ease',
              background: method === 'moonlight' ? 'rgba(0, 102, 255, 0.24)' : 'rgba(9, 14, 26, 0.8)',
              border: method === 'moonlight' ? '1px solid var(--blue-neon)' : '1px solid rgba(255,255,255,0.12)',
              color: method === 'moonlight' ? '#ffffff' : 'var(--text-secondary)',
              boxShadow: method === 'moonlight' ? '0 0 24px rgba(0, 240, 255, 0.22)' : 'none',
            }}
          >
            <Zap size={17} color="#38bdf8" />
            <span>OPCIÓN 2: SUNSHINE + MOONLIGHT (ULTRA BAJA LATENCIA)</span>
          </button>
        </div>

        {/* 3 Steps */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(260px, 1fr))',
            gap: '20px',
            marginBottom: '28px',
          }}
        >
          {activeSteps.map((s) => (
            <div
              key={s.num}
              className="tactical-card"
              style={{
                display: 'flex',
                flexDirection: 'column',
                padding: '28px 24px',
                background: 'rgba(9, 14, 26, 0.92)',
                border: '1px solid rgba(0, 102, 255, 0.32)',
              }}
            >
              <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '14px' }}>
                <span
                  style={{
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '2.2rem',
                    fontWeight: 900,
                    color: 'var(--blue-neon)',
                    opacity: 0.24,
                    lineHeight: 1,
                  }}
                >
                  {s.num}
                </span>
                <span
                  style={{
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '0.72rem',
                    fontWeight: 800,
                    letterSpacing: '0.12em',
                    color: 'var(--blue-neon)',
                    background: 'rgba(0, 240, 255, 0.1)',
                    border: '1px solid rgba(0, 240, 255, 0.28)',
                    padding: '3px 10px',
                    borderRadius: '4px',
                  }}
                >
                  PASO {s.num}
                </span>
              </div>

              <h3 style={{ fontSize: '1.12rem', fontWeight: 700, color: '#ffffff', marginBottom: '10px' }}>
                {s.title}
              </h3>

              <p style={{ color: 'var(--text-secondary)', fontSize: '0.92rem', lineHeight: 1.65, marginBottom: '14px', flexGrow: 1 }}>
                {s.desc}
              </p>

              <div
                style={{
                  background: 'rgba(5, 9, 18, 0.88)',
                  border: '1px solid rgba(0, 102, 255, 0.28)',
                  borderRadius: '6px',
                  padding: '9px 12px',
                  fontSize: '0.8rem',
                  color: '#93c5fd',
                  lineHeight: 1.45,
                  wordBreak: 'break-word',
                }}
              >
                {s.tip}
              </div>
            </div>
          ))}
        </div>

        {/* Official Download Links Row */}
        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            justifyContent: 'center',
            gap: '12px',
            marginBottom: '42px',
          }}
        >
          {method === 'steam' ? (
            <>
              <a
                href="https://store.steampowered.com/about/"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Monitor size={15} />
                <span>Steam (PC)</span>
                <ExternalLink size={13} />
              </a>
              <a
                href="https://play.google.com/store/apps/details?id=com.valvesoftware.steamlink"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Smartphone size={15} />
                <span>Steam Link (Android)</span>
                <ExternalLink size={13} />
              </a>
              <a
                href="https://apps.apple.com/app/steam-link/id1246969117"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Smartphone size={15} />
                <span>Steam Link (iPhone)</span>
                <ExternalLink size={13} />
              </a>
            </>
          ) : (
            <>
              <a
                href="https://github.com/LizardByte/Sunshine/releases/latest"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Monitor size={15} />
                <span>Sunshine (PC)</span>
                <ExternalLink size={13} />
              </a>
              <a
                href="https://play.google.com/store/apps/details?id=com.limelight"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Smartphone size={15} />
                <span>Moonlight (Android)</span>
                <ExternalLink size={13} />
              </a>
              <a
                href="https://apps.apple.com/app/moonlight-game-streaming/id1000551566"
                target="_blank"
                rel="noopener noreferrer"
                className="btn-secondary"
                style={{ padding: '11px 20px', fontSize: '0.88rem', gap: '8px' }}
              >
                <Smartphone size={15} />
                <span>Moonlight (iPhone)</span>
                <ExternalLink size={13} />
              </a>
            </>
          )}
        </div>

        {/* Recommended Touch / Controller Mapping */}
        <div
          style={{
            background: 'rgba(8, 14, 28, 0.88)',
            border: '1px solid rgba(0, 102, 255, 0.3)',
            borderRadius: '14px',
            padding: '26px 28px',
            marginBottom: '22px',
          }}
        >
          <div style={{ display: 'flex', alignItems: 'center', gap: '10px', marginBottom: '18px' }}>
            <Gamepad2 size={20} color="var(--blue-neon)" />
            <h3
              style={{
                fontFamily: 'var(--font-tactical)',
                fontSize: '1.08rem',
                fontWeight: 800,
                letterSpacing: '0.08em',
                color: '#ffffff',
                margin: 0,
              }}
            >
              CONTROLES TÁCTILES RECOMENDADOS (HUMANO Y LOBO)
            </h3>
          </div>

          <div
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))',
              gap: '12px',
            }}
          >
            {touchMap.map((m) => (
              <div
                key={m.key}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '12px',
                  background: 'rgba(5, 9, 18, 0.78)',
                  border: '1px solid rgba(255,255,255,0.07)',
                  borderRadius: '8px',
                  padding: '10px 14px',
                }}
              >
                <span
                  style={{
                    fontFamily: 'monospace',
                    fontSize: '0.78rem',
                    fontWeight: 800,
                    color: m.accent,
                    background: 'rgba(0, 102, 255, 0.14)',
                    border: `1px solid ${m.accent}55`,
                    padding: '4px 8px',
                    borderRadius: '5px',
                    whiteSpace: 'nowrap',
                  }}
                >
                  {m.key}
                </span>
                <span style={{ fontSize: '0.86rem', color: 'var(--text-primary)', lineHeight: 1.35 }}>
                  {m.action}
                </span>
              </div>
            ))}
          </div>
        </div>

        {/* Clear Requirement Notice */}
        <div
          style={{
            maxWidth: '920px',
            margin: '0 auto',
            background: 'rgba(10, 18, 36, 0.88)',
            border: '1px solid rgba(0, 240, 255, 0.3)',
            borderRadius: '12px',
            padding: '18px 24px',
            display: 'flex',
            alignItems: 'flex-start',
            gap: '14px',
          }}
        >
          <AlertCircle size={22} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
          <div style={{ fontSize: '0.9rem', color: 'var(--text-primary)', lineHeight: 1.6 }}>
            <strong style={{ color: 'var(--blue-neon)' }}>Requisito importante:</strong> el modo remoto transmite el juego en vivo desde tu{' '}
            <strong>PC Windows encendida con WolfTeam LATAM instalado</strong> hacia tu teléfono Android o iPhone (no es un APK independiente). Para mejor respuesta en partidas rápidas se recomienda WiFi 5 GHz o mando Bluetooth.
          </div>
        </div>
      </div>
    </section>
  );
};

export default MobilePlaySection;
