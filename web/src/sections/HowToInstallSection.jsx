import React from 'react';
import { serverConfig } from '../config/serverConfig';
import {
  Download,
  FolderOpen,
  Play,
  LogIn,
  ShieldCheck,
  ExternalLink,
  Terminal
} from 'lucide-react';

export const HowToInstallSection = () => {
  const steps = [
    {
      step: '01',
      label: 'PASO 1 · DESCARGA',
      title: 'Descarga el Instalador',
      icon: Download,
      color: '#00f0ff',
      colorBg: 'rgba(0,240,255,0.10)',
      colorBorder: 'rgba(0,240,255,0.30)',
      description:
        'Haz clic en el botón oficial para iniciar la descarga directa del instalador de WolfTeam LATAM v1.6.50 (.exe) con Launcher NEO y auto-actualizador.',
      badge: 'DESCARGA DIRECTA · v1.6.50',
      cta: {
        text: 'DESCARGAR INSTALADOR',
        href: serverConfig.downloadUrl
      }
    },
    {
      step: '02',
      label: 'PASO 2 · INSTALACIÓN',
      title: 'Ejecuta el Asistente',
      icon: FolderOpen,
      color: '#3b82f6',
      colorBg: 'rgba(59,130,246,0.10)',
      colorBorder: 'rgba(59,130,246,0.30)',
      description:
        'Abre el archivo .exe descargado para iniciar el asistente de instalación guiada (no requiere permisos de administrador).',
      badge: 'INSTALACIÓN GUIADA',
      codeSnippet: 'WolfTeam_Latam_Instalador.exe'
    },
    {
      step: '03',
      label: 'PASO 3 · A COMBATIR',
      title: 'Crea tu cuenta y Juega',
      icon: Play,
      color: '#22d3ee',
      colorBg: 'rgba(34,211,238,0.10)',
      colorBorder: 'rgba(34,211,238,0.30)',
      description:
        'Abre "WolfTeam Latam" desde el acceso directo del escritorio. Si eres nuevo, pulsa "CREAR CUENTA" dentro del launcher, inicia sesión y entra a la batalla.',
      badge: 'AUTO-ACTUALIZABLE',
      codeSnippet: 'WolfTeam Latam.exe'
    }
  ];

  return (
    <section id="como-jugar" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">

        {/* Section Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>GUÍA DE INSTALACIÓN</span>
          </div>
          <h2 className="section-title">
            ENTRA EN <span className="text-gradient-blue">3 PASOS</span>
          </h2>
          <p className="section-description">
            Descarga el instalador, ejecútalo en tu PC y estarás listo para jugar en cuestión de minutos.
          </p>
        </div>

        {/* Steps Grid */}
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fit, minmax(230px, 1fr))',
            gap: '22px',
            marginBottom: '44px'
          }}
        >
          {steps.map((item) => {
            const Icon = item.icon;
            return (
              <div
                key={item.step}
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  background: 'rgba(9, 14, 26, 0.92)',
                  border: `1px solid ${item.colorBorder}`,
                  borderRadius: '14px',
                  padding: '32px 26px 28px',
                  position: 'relative',
                  overflow: 'hidden',
                  transition: 'transform 0.25s ease, box-shadow 0.25s ease',
                  boxShadow: `0 0 24px ${item.colorBg}`
                }}
                onMouseEnter={e => {
                  e.currentTarget.style.transform = 'translateY(-5px)';
                  e.currentTarget.style.boxShadow = `0 18px 40px ${item.colorBg.replace('0.10', '0.22')}`;
                }}
                onMouseLeave={e => {
                  e.currentTarget.style.transform = 'translateY(0)';
                  e.currentTarget.style.boxShadow = `0 0 24px ${item.colorBg}`;
                }}
              >
                {/* Glowing top edge */}
                <div
                  style={{
                    position: 'absolute',
                    top: 0,
                    left: '20%',
                    right: '20%',
                    height: '2px',
                    background: `linear-gradient(90deg, transparent, ${item.color}, transparent)`
                  }}
                />

                {/* Step Number + Icon */}
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', marginBottom: '20px' }}>
                  <span
                    style={{
                      fontFamily: 'var(--font-tactical)',
                      fontSize: '2.8rem',
                      fontWeight: 900,
                      color: item.color,
                      opacity: 0.16,
                      lineHeight: 1,
                      userSelect: 'none'
                    }}
                  >
                    {item.step}
                  </span>
                  <div
                    style={{
                      width: '48px',
                      height: '48px',
                      borderRadius: '12px',
                      background: item.colorBg,
                      border: `1px solid ${item.colorBorder}`,
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: item.color
                    }}
                  >
                    <Icon size={22} />
                  </div>
                </div>

                {/* Step Label */}
                <span
                  style={{
                    display: 'inline-block',
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '0.7rem',
                    fontWeight: 800,
                    letterSpacing: '0.14em',
                    color: item.color,
                    background: item.colorBg,
                    border: `1px solid ${item.colorBorder}`,
                    padding: '3px 10px',
                    borderRadius: '4px',
                    marginBottom: '12px',
                    alignSelf: 'flex-start'
                  }}
                >
                  {item.label}
                </span>

                {/* Title */}
                <h3
                  style={{
                    fontSize: '1.12rem',
                    fontWeight: 700,
                    letterSpacing: '0.03em',
                    color: 'var(--text-primary)',
                    marginBottom: '10px'
                  }}
                >
                  {item.title}
                </h3>

                {/* Description */}
                <p
                  style={{
                    color: 'var(--text-secondary)',
                    fontSize: '0.91rem',
                    lineHeight: 1.65,
                    marginBottom: '16px',
                    flexGrow: 1
                  }}
                >
                  {item.description}
                </p>

                {/* Badge */}
                <span
                  style={{
                    display: 'inline-block',
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '0.72rem',
                    fontWeight: 700,
                    letterSpacing: '0.1em',
                    color: '#93c5fd',
                    background: 'rgba(0,102,255,0.12)',
                    border: '1px solid rgba(0,102,255,0.28)',
                    padding: '3px 10px',
                    borderRadius: '4px',
                    marginBottom: item.codeSnippet || item.cta ? '14px' : '0',
                    alignSelf: 'flex-start'
                  }}
                >
                  {item.badge}
                </span>

                {/* Code Chip */}
                {item.codeSnippet && (
                  <div
                    style={{
                      display: 'flex',
                      alignItems: 'center',
                      gap: '8px',
                      background: 'rgba(5,9,18,0.85)',
                      border: `1px solid ${item.colorBorder}`,
                      borderRadius: '6px',
                      padding: '8px 14px',
                      fontFamily: 'monospace',
                      fontSize: '0.85rem',
                      color: item.color,
                      marginTop: 'auto'
                    }}
                  >
                    <Terminal size={13} />
                    <span>{item.codeSnippet}</span>
                  </div>
                )}

                {/* Download CTA */}
                {item.cta && (
                  <a
                    href={item.cta.href}
                    target="_blank"
                    rel="noopener noreferrer"
                    className="btn-primary"
                    style={{
                      padding: '13px 20px',
                      fontSize: '0.92rem',
                      width: '100%',
                      marginTop: 'auto',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      gap: '8px'
                    }}
                  >
                    <Download size={17} />
                    <span>{item.cta.text}</span>
                    <ExternalLink size={13} style={{ opacity: 0.75 }} />
                  </a>
                )}
              </div>
            );
          })}
        </div>

        {/* Compatibility Banner */}
        <div
          style={{
            maxWidth: '860px',
            margin: '0 auto',
            background: 'rgba(10,18,36,0.88)',
            border: '1px solid rgba(0,240,255,0.32)',
            borderRadius: '12px',
            padding: '22px 28px',
            display: 'flex',
            alignItems: 'flex-start',
            gap: '18px',
            boxShadow: '0 8px 28px rgba(0,0,0,0.5)'
          }}
        >
          <div
            style={{
              width: '46px',
              height: '46px',
              borderRadius: '8px',
              background: 'rgba(0,240,255,0.1)',
              border: '1px solid rgba(0,240,255,0.38)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              color: 'var(--blue-neon)',
              flexShrink: 0
            }}
          >
            <ShieldCheck size={24} />
          </div>
          <div>
            <span
              style={{
                fontFamily: 'var(--font-tactical)',
                fontSize: '0.9rem',
                fontWeight: 800,
                color: 'var(--blue-neon)',
                letterSpacing: '0.08em',
                display: 'block',
                marginBottom: '5px'
              }}
            >
              CONSEJO DE INSTALACIÓN
            </span>
            <p style={{ color: 'var(--text-primary)', fontSize: '0.92rem', margin: 0, lineHeight: 1.6 }}>
              No necesitas programas de descompresión adicionales. Al abrir el instalador (.exe), si Windows muestra una ventana de aviso preventivo, haz clic en{' '}
              <strong>"Más información" → "Ejecutar de todas formas"</strong> para continuar con la instalación normal.
            </p>
          </div>
        </div>

      </div>
    </section>
  );
};

export default HowToInstallSection;
