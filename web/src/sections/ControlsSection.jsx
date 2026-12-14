import React from 'react';
import { Keyboard, MousePointer, ShieldCheck } from 'lucide-react';

export const ControlsSection = () => {
  const keyboardControls = [
    { key: 'W / A / S / D', action: 'Movimiento táctico', category: 'Navegación' },
    { key: 'ESPACIO', action: 'Saltar / Impulso', category: 'Movilidad' },
    { key: 'CTRL', action: 'Agacharse / Cubrirse', category: 'Táctica' },
    { key: '1 / 2', action: 'Cambiar Armas Principales', category: 'Arsenal' },
    { key: '3', action: 'Transformación (Lobo / Humano)', category: 'Poder Especial', highlight: true },
    { key: 'R', action: 'Recargar Munición', category: 'Armamento' },
    { key: 'TAB', action: 'Estado del Juego / Marcador', category: 'Información' },
    { key: 'SHIFT', action: 'Caminar / Silencioso', category: 'Sigilo' }
  ];

  return (
    <section id="controles" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>CONFIGURACIÓN BÁSICA</span>
          </div>
          <h2 className="section-title">
            CONTROLES DE <span className="text-gradient-blue">COMBATE</span>
          </h2>
          <p className="section-description">
            Distribución clásica de controles para dominar tanto el tiroteo balístico como los movimientos acrobáticos del lobo.
          </p>
        </div>

        {/* Visual Gaming Keyboard Layout / Grid */}
        <div 
          style={{
            maxWidth: '920px',
            margin: '0 auto',
            background: 'rgba(8, 13, 25, 0.85)',
            border: '1px solid rgba(0, 102, 255, 0.3)',
            borderRadius: '16px',
            padding: '36px',
            boxShadow: '0 16px 40px rgba(0, 0, 0, 0.7)'
          }}
        >
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              marginBottom: '28px',
              paddingBottom: '16px',
              borderBottom: '1px solid rgba(255, 255, 255, 0.08)'
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
              <Keyboard size={22} color="var(--blue-neon)" />
              <span
                style={{
                  fontFamily: 'var(--font-tactical)',
                  fontSize: '1.05rem',
                  fontWeight: 800,
                  letterSpacing: '0.1em'
                }}
              >
                MAPEO DE TECLADO CLÁSICO (DEFAULT)
              </span>
            </div>
            <div
              style={{
                display: 'inline-flex',
                alignItems: 'center',
                gap: '6px',
                color: 'var(--text-muted)',
                fontSize: '0.82rem'
              }}
            >
              <MousePointer size={14} />
              <span>Clic Izq: Disparar / Ataque</span>
            </div>
          </div>

          {/* Keycaps Grid */}
          <div 
            style={{
              display: 'grid',
              gridTemplateColumns: 'repeat(auto-fit, minmax(200px, 1fr))',
              gap: '16px'
            }}
          >
            {keyboardControls.map((item) => (
              <div
                key={item.key}
                style={{
                  display: 'flex',
                  alignItems: 'center',
                  gap: '16px',
                  background: item.highlight ? 'rgba(0, 102, 255, 0.15)' : 'rgba(14, 22, 40, 0.65)',
                  border: item.highlight ? '1px solid rgba(0, 240, 255, 0.5)' : '1px solid rgba(255, 255, 255, 0.08)',
                  borderRadius: '10px',
                  padding: '14px 18px',
                  transition: 'all 0.2s ease'
                }}
              >
                {/* 3D Keycap */}
                <div
                  style={{
                    minWidth: item.key.length > 3 ? '60px' : '44px',
                    height: '42px',
                    background: item.highlight 
                      ? 'linear-gradient(180deg, #1b3a6e 0%, #0d1e3d 100%)' 
                      : 'linear-gradient(180deg, #1f2b42 0%, #101726 100%)',
                    border: '1px solid rgba(255, 255, 255, 0.15)',
                    borderBottom: '3px solid rgba(0, 0, 0, 0.7)',
                    borderRadius: '6px',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    fontFamily: 'var(--font-tactical)',
                    fontWeight: 800,
                    fontSize: item.key.length > 5 ? '0.75rem' : '0.95rem',
                    color: item.highlight ? 'var(--blue-neon)' : '#ffffff',
                    boxShadow: item.highlight ? '0 0 14px rgba(0, 240, 255, 0.4)' : 'none',
                    padding: '0 8px'
                  }}
                >
                  {item.key}
                </div>

                <div style={{ display: 'flex', flexDirection: 'column' }}>
                  <span
                    style={{
                      fontFamily: 'var(--font-tactical)',
                      fontSize: '0.95rem',
                      fontWeight: 700,
                      color: item.highlight ? '#ffffff' : 'var(--text-primary)'
                    }}
                  >
                    {item.action}
                  </span>
                  <span
                    style={{
                      fontSize: '0.75rem',
                      color: item.highlight ? 'var(--blue-neon)' : 'var(--text-muted)',
                      textTransform: 'uppercase',
                      letterSpacing: '0.05em'
                    }}
                  >
                    {item.category}
                  </span>
                </div>
              </div>
            ))}
          </div>

          {/* Reference Notice */}
          <div
            style={{
              marginTop: '24px',
              paddingTop: '16px',
              borderTop: '1px solid rgba(255, 255, 255, 0.06)',
              fontSize: '0.84rem',
              color: 'var(--text-muted)',
              textAlign: 'center'
            }}
          >
            Nota: Valores conocidos clásicos de WolfTeam mostrados como referencia. Puedes reconfigurar tus teclas directamente en el menú de opciones del juego.
          </div>
        </div>
      </div>
    </section>
  );
};

export default ControlsSection;
