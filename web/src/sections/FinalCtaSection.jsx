import React from 'react';
import { Logo } from '../components/Logo';
import { serverConfig } from '../config/serverConfig';
import { Download, Monitor, ShieldCheck, Zap } from 'lucide-react';

export const FinalCtaSection = () => {
  return (
    <section
      style={{
        position: 'relative',
        padding: '120px 24px',
        overflow: 'hidden',
        textAlign: 'center',
        background: `radial-gradient(circle at 50% 50%, rgba(0, 102, 255, 0.18) 0%, #030508 75%)`,
        borderTop: '1px solid rgba(0, 102, 255, 0.25)',
        borderBottom: '1px solid rgba(0, 102, 255, 0.25)'
      }}
    >
      {/* Background Energy Glow lines */}
      <div
        style={{
          position: 'absolute',
          top: '50%',
          left: '50%',
          transform: 'translate(-50%, -50%)',
          width: '600px',
          height: '600px',
          borderRadius: '50%',
          background: 'radial-gradient(circle, rgba(0, 240, 255, 0.12) 0%, transparent 70%)',
          filter: 'blur(50px)',
          pointerEvents: 'none'
        }}
      />

      <div className="container" style={{ position: 'relative', zIndex: 2 }}>
        
        {/* Emblem/Logo */}
        <div style={{ display: 'flex', justifyContent: 'center', marginBottom: '24px' }}>
          <Logo size="large" showSubtitle={false} />
        </div>

        {/* Title */}
        <h2
          style={{
            fontFamily: 'var(--font-tactical)',
            fontSize: 'clamp(2rem, 4.5vw, 3.4rem)',
            fontWeight: 900,
            textTransform: 'uppercase',
            letterSpacing: '0.08em',
            color: '#ffffff',
            marginBottom: '16px',
            textShadow: '0 0 30px rgba(0, 102, 255, 0.4)'
          }}
        >
          ¿LISTO PARA ENTRAR AL <span className="text-gradient-blue">CAMPO DE BATALLA</span>?
        </h2>

        {/* Subtitle */}
        <p
          style={{
            maxWidth: '620px',
            margin: '0 auto 40px auto',
            color: 'var(--text-secondary)',
            fontSize: '1.15rem',
            lineHeight: 1.6
          }}
        >
          Descarga el cliente de WolfTeam LATAM y prepárate para jugar. El regreso de los combates clásicos te espera.
        </p>

        {/* Giant Download Button */}
        <div style={{ display: 'inline-flex', flexDirection: 'column', alignItems: 'center', gap: '18px', width: '100%', maxWidth: '440px' }}>
          <a
            href={serverConfig.downloadUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary"
            style={{
              padding: '18px 36px',
              fontSize: 'clamp(1.1rem, 2.5vw, 1.35rem)',
              borderRadius: '10px',
              width: '100%',
              boxShadow: '0 0 40px rgba(0, 102, 255, 0.8), 0 0 80px rgba(0, 240, 255, 0.4)'
            }}
            id="final-download-btn"
            aria-label="Descargar WolfTeam cliente completo"
          >
            <Download size={24} strokeWidth={2.8} />
            <span>DESCARGAR WOLFTEAM</span>
          </a>

          {/* Under-button descriptor */}
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: '8px',
              color: 'var(--blue-neon)',
              fontFamily: 'var(--font-tactical)',
              fontSize: '0.95rem',
              fontWeight: 700,
              letterSpacing: '0.1em'
            }}
          >
            <Monitor size={16} />
            <span>{serverConfig.targetOs} · {serverConfig.serverName}</span>
          </div>
        </div>

      </div>
    </section>
  );
};

export default FinalCtaSection;
