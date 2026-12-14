import React from 'react';
import { serverConfig } from '../config/serverConfig';
import { Skull, Bomb, Flag, Zap, Users, Info } from 'lucide-react';

export const GameModesSection = () => {
  const modes = [
    {
      id: 'deathmatch',
      icon: Skull,
      title: 'DEATHMATCH',
      type: 'TODOS CONTRA TODOS / EQUIPOS',
      description: 'El clásico combate sin descanso donde el objetivo es sumar bajas y dominar las zonas del mapa.'
    },
    {
      id: 'destruction',
      icon: Bomb,
      title: 'DESTRUCTION',
      type: 'TÁCTICO DE OBJETIVOS',
      description: 'Planta o desactiva explosivos en rondas tácticas donde la comunicación y los reflejos son vitales.'
    },
    {
      id: 'conquest',
      icon: Flag,
      title: 'CONQUEST',
      type: 'CONTROL DE PUNTOS',
      description: 'Captura y defiende bases estratégicas en el mapa para ganar puntos continuos de dominación.'
    },
    {
      id: 'wolf-combat',
      icon: Zap,
      title: 'WOLF COMBAT',
      type: 'COMBATE CUERPO A CUERPO',
      description: 'Enfrentamientos centrados en la movilidad y letalidad de las distintas transformaciones lupinas.'
    },
    {
      id: 'team-battles',
      icon: Users,
      title: 'TEAM BATTLES',
      type: 'ENFRENTAMIENTOS DE CLANES',
      description: 'Partidas organizadas de escuadrones 8v8 donde la sinergia de humanos y lobos decide la victoria.'
    }
  ];

  return (
    <section id="modos" className="section-wrapper" style={{ position: 'relative', background: 'rgba(5, 8, 16, 0.7)' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>MODALIDADES</span>
          </div>
          <h2 className="section-title">
            LA ESENCIA DEL <span className="text-gradient-blue">COMBATE</span>
          </h2>
          <p className="section-description">
            Inspirado en los modos más emblemáticos que convirtieron a WolfTeam en una leyenda de los shooters multijugador.
          </p>
        </div>

        {/* Game Modes Showcase */}
        <div 
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))',
            gap: '24px',
            marginBottom: '32px'
          }}
        >
          {modes.map((mode) => {
            const Icon = mode.icon;
            return (
              <div
                key={mode.id}
                className="tactical-card"
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  padding: '28px',
                  background: 'rgba(9, 15, 28, 0.75)',
                  border: '1px solid rgba(255, 255, 255, 0.08)'
                }}
              >
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '20px'
                  }}
                >
                  <div
                    style={{
                      width: '44px',
                      height: '44px',
                      borderRadius: '8px',
                      background: 'rgba(0, 102, 255, 0.15)',
                      border: '1px solid rgba(0, 240, 255, 0.3)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'var(--blue-neon)'
                    }}
                  >
                    <Icon size={20} />
                  </div>
                  <span
                    style={{
                      fontFamily: 'var(--font-tactical)',
                      fontSize: '0.75rem',
                      fontWeight: 700,
                      color: 'var(--metal-light)',
                      letterSpacing: '0.1em'
                    }}
                  >
                    REF. CLÁSICA
                  </span>
                </div>

                <span
                  style={{
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '0.8rem',
                    fontWeight: 700,
                    color: 'var(--blue-neon)',
                    letterSpacing: '0.12em',
                    textTransform: 'uppercase',
                    marginBottom: '4px'
                  }}
                >
                  {mode.type}
                </span>

                <h3
                  style={{
                    fontSize: '1.35rem',
                    marginBottom: '10px',
                    letterSpacing: '0.04em'
                  }}
                >
                  {mode.title}
                </h3>

                <p
                  style={{
                    color: 'var(--text-secondary)',
                    fontSize: '0.92rem',
                    lineHeight: 1.55,
                    marginTop: 'auto'
                  }}
                >
                  {mode.description}
                </p>
              </div>
            );
          })}
        </div>

        {/* Server Discretion Notice */}
        <div
          style={{
            maxWidth: '780px',
            margin: '0 auto',
            display: 'flex',
            alignItems: 'center',
            gap: '12px',
            background: 'rgba(12, 19, 36, 0.6)',
            border: '1px solid rgba(136, 153, 179, 0.2)',
            borderRadius: '8px',
            padding: '14px 20px',
            color: 'var(--text-secondary)',
            fontSize: '0.88rem'
          }}
        >
          <Info size={18} color="var(--blue-neon)" style={{ flexShrink: 0 }} />
          <span>{serverConfig.modesNote}</span>
        </div>
      </div>
    </section>
  );
};

export default GameModesSection;
