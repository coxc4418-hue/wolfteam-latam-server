import React from 'react';
import { Logo } from '../components/Logo';
import { serverConfig } from '../config/serverConfig';
import { Download, Shield, ChevronUp } from 'lucide-react';

export const FooterSection = () => {
  const scrollToTop = () => {
    window.scrollTo({ top: 0, behavior: 'smooth' });
  };

  return (
    <footer
      style={{
        background: '#020306',
        borderTop: '1px solid rgba(255, 255, 255, 0.08)',
        paddingTop: '60px',
        paddingBottom: '40px',
        color: 'var(--text-secondary)',
        position: 'relative'
      }}
    >
      <div className="container">
        {/* Main Footer Row */}
        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: '30px',
            marginBottom: '40px',
            paddingBottom: '36px',
            borderBottom: '1px solid rgba(255, 255, 255, 0.06)'
          }}
        >
          {/* Logo & Description */}
          <div style={{ maxWidth: '420px' }}>
            <Logo size="small" showSubtitle={false} />
            <p
              style={{
                marginTop: '14px',
                fontSize: '0.92rem',
                lineHeight: 1.6,
                color: 'var(--text-secondary)'
              }}
            >
              Servidor privado/comunitario de WolfTeam para jugadores de Latinoamérica.
            </p>
          </div>

          {/* Navigation Links */}
          <div
            style={{
              display: 'flex',
              flexWrap: 'wrap',
              gap: '28px',
              fontFamily: 'var(--font-tactical)',
              fontSize: '0.98rem',
              fontWeight: 700,
              letterSpacing: '0.08em'
            }}
          >
            <a href="#hero" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>INICIO</a>
            <a href="#servidor" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>SERVIDOR</a>
            <a href="#como-jugar" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>CÓMO JUGAR</a>
            <a href="#modos" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>MODOS</a>
            <a href="#jugar-en-celular" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>MÓVIL</a>
            <a href="#faq" style={{ color: 'var(--text-secondary)', textDecoration: 'none' }}>FAQ</a>
            <a 
              href={serverConfig.downloadUrl} 
              target="_blank" 
              rel="noopener noreferrer"
              style={{ color: 'var(--blue-neon)', textDecoration: 'none', display: 'flex', alignItems: 'center', gap: '4px' }}
            >
              <Download size={14} />
              <span>DESCARGAR</span>
            </a>
          </div>

          {/* Scroll to Top button */}
          <button
            onClick={scrollToTop}
            aria-label="Volver arriba"
            style={{
              background: 'rgba(14, 22, 40, 0.8)',
              border: '1px solid rgba(0, 102, 255, 0.3)',
              color: 'var(--blue-neon)',
              padding: '10px 14px',
              borderRadius: '6px',
              cursor: 'pointer',
              display: 'flex',
              alignItems: 'center',
              gap: '6px',
              fontFamily: 'var(--font-tactical)',
              fontSize: '0.85rem',
              fontWeight: 700
            }}
          >
            <span>SUBIR</span>
            <ChevronUp size={16} />
          </button>
        </div>

        {/* Legal Disclaimer & Copyright */}
        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            gap: '12px',
            fontSize: '0.82rem',
            color: 'var(--text-muted)',
            textAlign: 'center'
          }}
        >
          <p>
            © 2026 WolfTeam LATAM. Todos los derechos reservados.
          </p>
          <p style={{ maxWidth: '850px', margin: '0 auto', opacity: 0.8, lineHeight: 1.5 }}>
            WolfTeam LATAM es un proyecto de servidor privado/comunitario y no pretende representar oficialmente a los desarrolladores o propietarios de la franquicia.
          </p>
        </div>
      </div>
    </footer>
  );
};

export default FooterSection;
