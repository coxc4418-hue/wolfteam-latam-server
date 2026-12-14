import React from 'react';
import { Users, Crosshair, Zap, Trophy, Shield, Globe } from 'lucide-react';

export const ServerAboutSection = () => {
  const pillars = [
    {
      id: 'comunidad',
      icon: Users,
      tag: '01 / LATAM',
      title: 'COMUNIDAD',
      description: 'Un espacio dedicado para jugadores de toda Latinoamérica, reuniendo veteranos y nuevos talentos en una sola arena.',
      glowColor: 'rgba(0, 102, 255, 0.4)'
    },
    {
      id: 'combate',
      icon: Crosshair,
      tag: '02 / FPS',
      title: 'COMBATE',
      description: 'Acción FPS pura y enfrentamientos dinámicos con respuesta rápida, tiroteos intensos y control total del arsenal táctico.',
      glowColor: 'rgba(0, 240, 255, 0.4)'
    },
    {
      id: 'humano-lobo',
      icon: Zap,
      tag: '03 / HÍBRIDO',
      title: 'HUMANO VS LOBO',
      description: 'La característica diferencial de WolfTeam: alterna entre armas de fuego balísticas y garras brutales cuerpo a cuerpo.',
      glowColor: 'rgba(56, 189, 248, 0.4)'
    },
    {
      id: 'competencia',
      icon: Trophy,
      tag: '04 / ESPORTS',
      title: 'COMPETENCIA',
      description: 'Enfrentamientos, estrategia de equipo, dominio de mapas y habilidad en combates donde cada segundo define la victoria.',
      glowColor: 'rgba(0, 102, 255, 0.4)'
    }
  ];

  return (
    <section id="servidor" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">
        {/* Section Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>EL PROYECTO</span>
          </div>
          <h2 className="section-title">
            BIENVENIDO A <span className="text-gradient-blue">WOLFTEAM LATAM</span>
          </h2>
          <p className="section-description">
            Una experiencia creada para los jugadores que quieren volver al campo de batalla,
            competir, transformarse y disfrutar de la esencia de WolfTeam junto a la comunidad LATAM.
          </p>
        </div>

        {/* 4 Feature Pillars Grid */}
        <div className="grid-4">
          {pillars.map((pillar) => {
            const Icon = pillar.icon;
            return (
              <div 
                key={pillar.id}
                className="tactical-card"
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  padding: '32px 24px'
                }}
              >
                {/* Tactical Tag & Icon Header */}
                <div 
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '24px'
                  }}
                >
                  <div
                    style={{
                      width: '52px',
                      height: '52px',
                      borderRadius: '10px',
                      background: 'rgba(0, 102, 255, 0.14)',
                      border: '1px solid rgba(0, 240, 255, 0.3)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'var(--blue-neon)',
                      boxShadow: '0 0 20px rgba(0, 102, 255, 0.25)'
                    }}
                  >
                    <Icon size={24} />
                  </div>
                  <span
                    style={{
                      fontFamily: 'var(--font-tactical)',
                      fontSize: '0.82rem',
                      fontWeight: 700,
                      color: 'var(--metal-light)',
                      letterSpacing: '0.12em'
                    }}
                  >
                    {pillar.tag}
                  </span>
                </div>

                {/* Title */}
                <h3
                  style={{
                    fontSize: '1.25rem',
                    marginBottom: '12px',
                    letterSpacing: '0.06em'
                  }}
                >
                  {pillar.title}
                </h3>

                {/* Description */}
                <p
                  style={{
                    color: 'var(--text-secondary)',
                    fontSize: '0.94rem',
                    lineHeight: 1.6,
                    marginTop: 'auto'
                  }}
                >
                  {pillar.description}
                </p>

                {/* Subtle corner line decor */}
                <div
                  style={{
                    marginTop: '20px',
                    height: '2px',
                    width: '32px',
                    background: 'linear-gradient(90deg, var(--blue-neon), transparent)'
                  }}
                />
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};

export default ServerAboutSection;
