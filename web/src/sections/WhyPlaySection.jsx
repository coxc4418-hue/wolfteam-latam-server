import React from 'react';
import { Target, ShieldAlert, Flame, Swords } from 'lucide-react';

export const WhyPlaySection = () => {
  const concepts = [
    {
      id: 'tu-arma',
      icon: Target,
      number: '01',
      title: 'TU ARMA',
      highlight: 'Precisión Balística',
      desc: 'Domina rifles de asalto, rifles de francotirador y subfusiles con retroceso auténtico y letalidad milimétrica.',
      bgPattern: 'radial-gradient(circle at 80% 20%, rgba(0, 102, 255, 0.25), transparent 70%)'
    },
    {
      id: 'tu-estrategia',
      icon: ShieldAlert,
      number: '02',
      title: 'TU ESTRATEGIA',
      highlight: 'Sinergia de Escuadrón',
      desc: 'Combina fuego de cobertura a distancia con asaltos de flanqueo cuerpo a cuerpo para romper las defensas rivales.',
      bgPattern: 'radial-gradient(circle at 80% 20%, rgba(0, 240, 255, 0.2), transparent 70%)'
    },
    {
      id: 'tu-transformacion',
      icon: Flame,
      number: '03',
      title: 'TU TRANSFORMACIÓN',
      highlight: 'Velocidad y Furia',
      desc: 'Cambia a forma de lobo para escalar muros, saltar distancias extraordinarias y abatir enemigos con garras desbastadoras.',
      bgPattern: 'radial-gradient(circle at 80% 20%, rgba(0, 102, 255, 0.3), transparent 70%)'
    },
    {
      id: 'tu-batalla',
      icon: Swords,
      number: '04',
      title: 'TU BATALLA',
      highlight: 'Comunidad Competitiva',
      desc: 'Mídete ante los mejores clanes y jugadores de la región en servidores con latencia optimizada para Latinoamérica.',
      bgPattern: 'radial-gradient(circle at 80% 20%, rgba(0, 240, 255, 0.25), transparent 70%)'
    }
  ];

  return (
    <section className="section-wrapper" style={{ position: 'relative', background: 'rgba(4, 7, 13, 0.6)' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>LA EXPERIENCIA</span>
          </div>
          <h2 className="section-title">
            ¿POR QUÉ JUGAR EN <span className="text-gradient-blue">WOLFTEAM LATAM</span>?
          </h2>
          <p className="section-description">
            Una propuesta diseñada con el espíritu de los combates clásicos, creada por y para la comunidad apasionada de la región.
          </p>
        </div>

        {/* Esports Concept Cards */}
        <div className="grid-2" style={{ gap: '28px' }}>
          {concepts.map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.id}
                className="tactical-card"
                style={{
                  background: `${item.bgPattern}, var(--bg-dark-card)`,
                  padding: '36px 32px',
                  display: 'flex',
                  flexDirection: 'column',
                  position: 'relative'
                }}
              >
                {/* Top Row: Number & Icon */}
                <div
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    marginBottom: '20px'
                  }}
                >
                  <span
                    style={{
                      fontFamily: 'var(--font-display)',
                      fontSize: '2.5rem',
                      fontWeight: 900,
                      color: 'rgba(255, 255, 255, 0.08)',
                      letterSpacing: '-0.02em',
                      lineHeight: 1
                    }}
                  >
                    {item.number}
                  </span>

                  <div
                    style={{
                      width: '48px',
                      height: '48px',
                      borderRadius: '8px',
                      background: 'rgba(0, 102, 255, 0.15)',
                      border: '1px solid rgba(0, 240, 255, 0.3)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'var(--blue-neon)'
                    }}
                  >
                    <Icon size={22} />
                  </div>
                </div>

                {/* Subtitle Accent */}
                <span
                  style={{
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '0.85rem',
                    fontWeight: 700,
                    color: 'var(--blue-neon)',
                    letterSpacing: '0.15em',
                    textTransform: 'uppercase',
                    marginBottom: '6px'
                  }}
                >
                  {item.highlight}
                </span>

                {/* Title */}
                <h3
                  style={{
                    fontSize: '1.6rem',
                    marginBottom: '14px',
                    letterSpacing: '0.04em'
                  }}
                >
                  {item.title}
                </h3>

                {/* Description */}
                <p
                  style={{
                    color: 'var(--text-secondary)',
                    fontSize: '0.98rem',
                    lineHeight: 1.65
                  }}
                >
                  {item.desc}
                </p>

                {/* Cyber tech corner line */}
                <div
                  style={{
                    position: 'absolute',
                    bottom: '16px',
                    right: '20px',
                    display: 'flex',
                    gap: '4px'
                  }}
                >
                  <div style={{ width: '12px', height: '2px', background: 'rgba(0, 240, 255, 0.3)' }} />
                  <div style={{ width: '4px', height: '2px', background: 'var(--blue-neon)' }} />
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};

export default WhyPlaySection;
