import React from 'react';
import { Logo } from '../components/Logo';
import { serverConfig } from '../config/serverConfig';
import { Download, ChevronRight, Monitor, ShieldCheck, AlertCircle, Sparkles } from 'lucide-react';

export const HeroSection = () => {
  return (
    <section
      id="hero"
      style={{
        position: 'relative',
        minHeight: '100vh',
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center',
        paddingTop: 'calc(var(--nav-height) + 40px)',
        paddingBottom: '80px',
        overflow: 'hidden',
        background: `radial-gradient(ellipse at 50% 35%, rgba(4, 9, 20, 0.45) 0%, #030508 92%), url('/assets/fortress_hero.jpg') center top/cover no-repeat`
      }}
    >
      {/* Cinematic Ambient Overlays */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background: 'linear-gradient(to bottom, rgba(3, 5, 8, 0.5) 0%, rgba(3, 5, 8, 0.2) 50%, #030508 100%)',
          pointerEvents: 'none'
        }}
      />

      {/* Subtle Energy Scanline Overlay */}
      <div
        style={{
          position: 'absolute',
          inset: 0,
          backgroundImage: 'radial-gradient(circle at 50% 25%, rgba(0, 102, 255, 0.25) 0%, transparent 60%)',
          pointerEvents: 'none'
        }}
      />

      <div className="container" style={{ position: 'relative', zIndex: 2, textAlign: 'center' }}>
        
        {/* HUD Server Status Tag */}
        <div style={{ display: 'inline-flex', justifyContent: 'center', marginBottom: '28px' }}>
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '10px',
              padding: '8px 20px',
              background: 'rgba(8, 15, 30, 0.85)',
              border: '1px solid rgba(0, 240, 255, 0.3)',
              borderRadius: '9999px',
              backdropFilter: 'blur(10px)',
              boxShadow: '0 0 20px rgba(0, 102, 255, 0.25)'
            }}
          >
            <span
              style={{
                width: '8px',
                height: '8px',
                borderRadius: '50%',
                background: 'var(--blue-neon)',
                boxShadow: '0 0 10px var(--blue-neon)',
                animation: 'pulse-dot 2s infinite'
              }}
            />
            <span
              style={{
                fontFamily: 'var(--font-tactical)',
                fontSize: '0.9rem',
                fontWeight: 700,
                letterSpacing: '0.12em',
                color: 'var(--text-white)'
              }}
            >
              SERVIDOR OFICIAL LATAM · WINDOWS PC
            </span>
          </div>
        </div>

        {/* Central Protagonist Logo */}
        <div 
          style={{
            display: 'flex',
            justifyContent: 'center',
            marginBottom: '20px',
            animation: 'subtle-float 6s ease-in-out infinite'
          }}
        >
          <Logo size="hero" showSubtitle={true} />
        </div>

        {/* Slogan */}
        <h1
          style={{
            fontFamily: 'var(--font-tactical)',
            fontSize: 'clamp(1.5rem, 3.5vw, 2.6rem)',
            fontWeight: 800,
            textTransform: 'uppercase',
            letterSpacing: '0.12em',
            color: 'var(--text-white)',
            marginBottom: '16px',
            textShadow: '0 0 25px rgba(0, 102, 255, 0.4)'
          }}
        >
          {serverConfig.slogan}
        </h1>

        {/* Subtitle / Value proposition */}
        <p
          style={{
            maxWidth: '680px',
            margin: '0 auto 40px auto',
            color: 'var(--text-secondary)',
            fontSize: 'clamp(1rem, 1.8vw, 1.15rem)',
            lineHeight: 1.7
          }}
        >
          El clásico FPS táctico donde humanos y hombres lobo chocan en combates de alta velocidad.
          Descarga el cliente, forma tu clan y domina el campo de batalla latinoamericano.
        </p>

        {/* Primary Action Buttons */}
        <div
          style={{
            display: 'flex',
            flexWrap: 'wrap',
            alignItems: 'center',
            justifyContent: 'center',
            gap: '20px',
            marginBottom: '44px'
          }}
        >
          {/* Main Download CTA Button */}
          <a
            href={serverConfig.downloadUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary"
            style={{
              padding: '18px 42px',
              fontSize: '1.25rem',
              borderRadius: '8px'
            }}
            id="hero-download-btn"
            aria-label="Descargar juego WolfTeam LATAM"
          >
            <Download size={22} strokeWidth={2.6} />
            <span>DESCARGAR JUEGO</span>
          </a>

          {/* How to Play / Guide Button */}
          <a
            href="#como-jugar"
            className="btn-secondary"
            style={{
              padding: '18px 36px',
              fontSize: '1.15rem',
              borderRadius: '8px'
            }}
            id="hero-guide-btn"
            aria-label="Ver guía de cómo jugar e instalar"
          >
            <span>CÓMO JUGAR</span>
            <ChevronRight size={20} />
          </a>
        </div>

        {/* Section 4: Clear Download Context & Launcher Instructions */}
        <div
          style={{
            maxWidth: '720px',
            margin: '0 auto',
            background: 'rgba(8, 14, 28, 0.75)',
            border: '1px solid rgba(0, 102, 255, 0.28)',
            backdropFilter: 'blur(12px)',
            borderRadius: '12px',
            padding: '22px 28px',
            boxShadow: '0 12px 30px rgba(0, 0, 0, 0.5), inset 0 1px 0 rgba(255, 255, 255, 0.05)'
          }}
        >
          <div
            style={{
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              gap: '10px',
              marginBottom: '10px',
              color: 'var(--blue-neon)',
              fontFamily: 'var(--font-tactical)',
              fontSize: '1rem',
              fontWeight: 700,
              letterSpacing: '0.08em'
            }}
          >
            <Monitor size={18} />
            <span>Cliente oficial WolfTeam LATAM · {serverConfig.serverStatus.clientVersion} · {serverConfig.targetOs}</span>
          </div>

          <p
            style={{
              color: 'var(--text-primary)',
              fontSize: '0.98rem',
              marginBottom: '12px',
              fontWeight: 500
            }}
          >
            Descarga directa del instalador oficial <strong>.exe</strong> con Launcher NEO, registro integrado y auto-actualizador.
          </p>

          {/* Clear instruction box for non-technical users */}
          <div
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              gap: '10px',
              background: 'rgba(0, 102, 255, 0.12)',
              border: '1px solid rgba(0, 240, 255, 0.25)',
              padding: '10px 18px',
              borderRadius: '8px',
              color: '#dbeafe',
              fontSize: '0.88rem',
              textAlign: 'left'
            }}
          >
            <AlertCircle size={18} color="var(--blue-neon)" style={{ flexShrink: 0 }} />
            <span>
              Instalador guiado con actualizaciones automáticas: solo descargar, instalar, crear cuenta y jugar.
            </span>
          </div>
        </div>

      </div>

      {/* Decorative Bottom Gradient Fade into content */}
      <div
        style={{
          position: 'absolute',
          bottom: 0,
          left: 0,
          width: '100%',
          height: '100px',
          background: 'linear-gradient(to top, var(--bg-dark-0), transparent)',
          pointerEvents: 'none'
        }}
      />
    </section>
  );
};

export default HeroSection;
