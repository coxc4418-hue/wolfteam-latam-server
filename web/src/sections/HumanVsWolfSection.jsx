import React, { useState } from 'react';
import { Crosshair, Zap, Shield, Flame, Activity, Move, Radio } from 'lucide-react';

export const HumanVsWolfSection = () => {
  const [activeSide, setActiveSide] = useState('both'); // 'human' | 'wolf' | 'both'

  return (
    <section 
      id="humano-lobo" 
      className="section-wrapper" 
      style={{ 
        position: 'relative',
        background: 'linear-gradient(180deg, var(--bg-dark-0) 0%, #060a14 50%, var(--bg-dark-0) 100%)',
        overflow: 'hidden'
      }}
    >
      <div className="container">
        {/* Section Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>DUALIDAD DE COMBATE</span>
          </div>
          <h2 className="section-title">
            HUMANO <span className="text-gradient-blue">VS</span> LOBO
          </h2>
          <p className="section-description">
            WolfTeam redefine el FPS táctico permitiéndote alternar instantáneamente entre la precisión balística del soldado y el poderío salvaje del hombre lobo.
          </p>
        </div>

        {/* Interactive Split Showcase */}
        <div 
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr 1fr',
            gap: '24px',
            position: 'relative',
            borderRadius: '16px',
            overflow: 'hidden'
          }}
          className="human-wolf-grid"
        >
          {/* ================= LEFT: FORMA HUMANA ================= */}
          <div
            onMouseEnter={() => setActiveSide('human')}
            onMouseLeave={() => setActiveSide('both')}
            style={{
              position: 'relative',
              borderRadius: '16px',
              border: '1px solid rgba(0, 102, 255, 0.4)',
              background: '#070c18',
              overflow: 'hidden',
              minHeight: '520px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'flex-end',
              padding: '36px',
              transition: 'all 0.4s cubic-bezier(0.16, 1, 0.3, 1)',
              boxShadow: activeSide === 'human' 
                ? '0 0 50px rgba(0, 102, 255, 0.4)' 
                : '0 10px 30px rgba(0, 0, 0, 0.6)',
              transform: activeSide === 'human' ? 'scale(1.01)' : 'scale(1)'
            }}
          >
            {/* Background Soldier Image */}
            <div
              style={{
                position: 'absolute',
                inset: 0,
                backgroundImage: `url('/assets/human_soldier.jpg')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center 20%',
                opacity: activeSide === 'wolf' ? 0.35 : 0.75,
                transition: 'opacity 0.4s ease, transform 0.6s ease',
                transform: activeSide === 'human' ? 'scale(1.05)' : 'scale(1)'
              }}
            />

            {/* Gradient Dark Overlay */}
            <div
              style={{
                position: 'absolute',
                inset: 0,
                background: 'linear-gradient(to top, #050914 25%, rgba(5, 9, 20, 0.6) 65%, rgba(5, 9, 20, 0.2) 100%)'
              }}
            />

            {/* Tactical Tag */}
            <div style={{ position: 'relative', zIndex: 2, marginBottom: '12px' }}>
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: '8px',
                  background: 'rgba(0, 102, 255, 0.25)',
                  border: '1px solid rgba(0, 102, 255, 0.6)',
                  padding: '5px 14px',
                  borderRadius: '6px',
                  fontFamily: 'var(--font-tactical)',
                  fontSize: '0.82rem',
                  fontWeight: 800,
                  letterSpacing: '0.12em',
                  color: '#93c5fd'
                }}
              >
                <Crosshair size={14} />
                ARSENAL MILITAR & TIROTEO TÁCTICO
              </span>
            </div>

            {/* Content */}
            <div style={{ position: 'relative', zIndex: 2 }}>
              <h3
                style={{
                  fontSize: 'clamp(1.8rem, 3vw, 2.4rem)',
                  textTransform: 'uppercase',
                  marginBottom: '14px',
                  letterSpacing: '0.04em'
                }}
              >
                FORMA HUMANA
              </h3>

              <p
                style={{
                  color: 'var(--text-secondary)',
                  fontSize: '0.98rem',
                  lineHeight: 1.65,
                  marginBottom: '20px'
                }}
              >
                Especialista en combate balístico a media y larga distancia. Controla fusiles, rifles francotirador y granadas para defender posiciones y frenar las arremetidas enemigas con fuego concentrado.
              </p>

              {/* Attributes Chips */}
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px' }}>
                <div className="stat-chip">
                  <Crosshair size={14} color="#60a5fa" />
                  <span>Precisión Balística</span>
                </div>
                <div className="stat-chip">
                  <Radio size={14} color="#60a5fa" />
                  <span>Combate a Distancia</span>
                </div>
                <div className="stat-chip">
                  <Shield size={14} color="#60a5fa" />
                  <span>Cobertura Táctica</span>
                </div>
              </div>
            </div>
          </div>

          {/* ================= RIGHT: FORMA LOBO ================= */}
          <div
            onMouseEnter={() => setActiveSide('wolf')}
            onMouseLeave={() => setActiveSide('both')}
            style={{
              position: 'relative',
              borderRadius: '16px',
              border: '1px solid rgba(0, 240, 255, 0.45)',
              background: '#070d1a',
              overflow: 'hidden',
              minHeight: '520px',
              display: 'flex',
              flexDirection: 'column',
              justifyContent: 'flex-end',
              padding: '36px',
              transition: 'all 0.4s cubic-bezier(0.16, 1, 0.3, 1)',
              boxShadow: activeSide === 'wolf' 
                ? '0 0 55px rgba(0, 240, 255, 0.45)' 
                : '0 10px 30px rgba(0, 0, 0, 0.6)',
              transform: activeSide === 'wolf' ? 'scale(1.01)' : 'scale(1)'
            }}
          >
            {/* Background Werewolf Image */}
            <div
              style={{
                position: 'absolute',
                inset: 0,
                backgroundImage: `url('/assets/werewolf_beast.jpg')`,
                backgroundSize: 'cover',
                backgroundPosition: 'center 20%',
                opacity: activeSide === 'human' ? 0.35 : 0.8,
                transition: 'opacity 0.4s ease, transform 0.6s ease',
                transform: activeSide === 'wolf' ? 'scale(1.05)' : 'scale(1)'
              }}
            />

            {/* Gradient Dark Overlay */}
            <div
              style={{
                position: 'absolute',
                inset: 0,
                background: 'linear-gradient(to top, #050a16 25%, rgba(5, 10, 22, 0.6) 65%, rgba(5, 10, 22, 0.2) 100%)'
              }}
            />

            {/* Tactical Tag */}
            <div style={{ position: 'relative', zIndex: 2, marginBottom: '12px' }}>
              <span
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: '8px',
                  background: 'rgba(0, 240, 255, 0.2)',
                  border: '1px solid rgba(0, 240, 255, 0.6)',
                  padding: '5px 14px',
                  borderRadius: '6px',
                  fontFamily: 'var(--font-tactical)',
                  fontSize: '0.82rem',
                  fontWeight: 800,
                  letterSpacing: '0.12em',
                  color: 'var(--blue-neon)'
                }}
              >
                <Flame size={14} />
                APEX PREDATOR & MOVILIDAD AGRESIVA
              </span>
            </div>

            {/* Content */}
            <div style={{ position: 'relative', zIndex: 2 }}>
              <h3
                style={{
                  fontSize: 'clamp(1.8rem, 3vw, 2.4rem)',
                  textTransform: 'uppercase',
                  marginBottom: '14px',
                  letterSpacing: '0.04em',
                  color: '#ffffff'
                }}
              >
                FORMA LOBO
              </h3>

              <p
                style={{
                  color: 'var(--text-secondary)',
                  fontSize: '0.98rem',
                  lineHeight: 1.65,
                  marginBottom: '20px'
                }}
              >
                El poder de la bestia cibernética desatada. Obtén velocidad sobrehumana, trepa muros verticales y ejecuta zarpazos mortales en combates a corta distancia imposibles de esquivar.
              </p>

              {/* Attributes Chips */}
              <div style={{ display: 'flex', flexWrap: 'wrap', gap: '10px' }}>
                <div className="stat-chip neon-chip">
                  <Activity size={14} color="var(--blue-neon)" />
                  <span>Velocidad Extrema</span>
                </div>
                <div className="stat-chip neon-chip">
                  <Move size={14} color="var(--blue-neon)" />
                  <span>Trepar Muros</span>
                </div>
                <div className="stat-chip neon-chip">
                  <Zap size={14} color="var(--blue-neon)" />
                  <span>Golpes Devastadores</span>
                </div>
              </div>
            </div>
          </div>
        </div>

        {/* Central Tactical Hint */}
        <div
          style={{
            marginTop: '32px',
            textAlign: 'center',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '12px',
            color: 'var(--text-muted)',
            fontFamily: 'var(--font-tactical)',
            fontSize: '0.92rem',
            letterSpacing: '0.1em'
          }}
        >
          <span style={{ width: '40px', height: '1px', background: 'rgba(255, 255, 255, 0.1)' }} />
          <span>PRESIONA LA TECLA [3] EN EL JUEGO PARA CAMBIAR ENTRE HUMANO Y LOBO</span>
          <span style={{ width: '40px', height: '1px', background: 'rgba(255, 255, 255, 0.1)' }} />
        </div>
      </div>

      <style>{`
        .stat-chip {
          display: inline-flex;
          align-items: center;
          gap: 6px;
          background: rgba(15, 23, 42, 0.8);
          border: 1px solid rgba(255, 255, 255, 0.1);
          padding: 6px 14px;
          border-radius: 6px;
          font-family: var(--font-tactical);
          font-size: 0.85rem;
          font-weight: 700;
          color: var(--text-primary);
          letter-spacing: 0.04em;
        }
        .stat-chip.neon-chip {
          border-color: rgba(0, 240, 255, 0.35);
          color: #e0f2fe;
        }
        @media (max-width: 840px) {
          .human-wolf-grid {
            grid-template-columns: 1fr !important;
          }
        }
      `}</style>
    </section>
  );
};

export default HumanVsWolfSection;
