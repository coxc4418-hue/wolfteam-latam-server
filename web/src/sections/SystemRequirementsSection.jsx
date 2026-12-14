import React from 'react';
import { serverConfig } from '../config/serverConfig';
import { Cpu, HardDrive, Monitor, CheckCircle, AlertTriangle } from 'lucide-react';

export const SystemRequirementsSection = () => {
  return (
    <section className="section-wrapper" style={{ position: 'relative', background: 'rgba(4, 7, 14, 0.5)' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>COMPATIBILIDAD</span>
          </div>
          <h2 className="section-title">
            ¿TU PC <span className="text-gradient-blue">ESTÁ LISTA</span>?
          </h2>
          <p className="section-description">
            WolfTeam es un título ágil y optimizado para ejecutarse con fluidez en la gran mayoría de ordenadores modernos con Windows.
          </p>
        </div>

        {/* Requirements Comparison Cards */}
        <div className="grid-2" style={{ maxWidth: '960px', margin: '0 auto 36px auto' }}>
          
          {/* Mínimos (Referencia) */}
          <div
            className="tactical-card"
            style={{
              padding: '32px',
              border: '1px solid rgba(255, 255, 255, 0.1)',
              background: 'rgba(8, 14, 25, 0.8)'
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
              <h3 style={{ fontSize: '1.3rem' }}>REQUISITOS MÍNIMOS</h3>
              <span
                style={{
                  fontFamily: 'var(--font-tactical)',
                  fontSize: '0.8rem',
                  color: 'var(--text-muted)',
                  letterSpacing: '0.1em'
                }}
              >
                REFERENCIA
              </span>
            </div>

            <ul style={{ listStyle: 'none', display: 'flex', flexDirection: 'column', gap: '14px' }}>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <Monitor size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Sistema Operativo:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Windows 7 / 8 / 10 / 11</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <Cpu size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Procesador:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Intel Core 2 Duo o equivalente AMD</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <Monitor size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Memoria RAM:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>2 GB de RAM</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <HardDrive size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Almacenamiento:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Espacio libre en disco para cliente y parches</span>
                </div>
              </li>
            </ul>
          </div>

          {/* Recomendados (Referencia) */}
          <div
            className="tactical-card"
            style={{
              padding: '32px',
              border: '1px solid rgba(0, 102, 255, 0.4)',
              background: 'rgba(10, 18, 34, 0.85)',
              boxShadow: '0 0 25px rgba(0, 102, 255, 0.15)'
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
              <h3 style={{ fontSize: '1.3rem', color: '#ffffff' }}>REQUISITOS RECOMENDADOS</h3>
              <span
                style={{
                  fontFamily: 'var(--font-tactical)',
                  fontSize: '0.8rem',
                  color: 'var(--blue-neon)',
                  letterSpacing: '0.1em'
                }}
              >
                ÓPTIMO
              </span>
            </div>

            <ul style={{ listStyle: 'none', display: 'flex', flexDirection: 'column', gap: '14px' }}>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <CheckCircle size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Sistema Operativo:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Windows 10 / 11 (64-bit)</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <Cpu size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Procesador:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Intel Core i3 / AMD Ryzen 3 o superior</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <Monitor size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Memoria RAM:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>4 GB de RAM o superior</span>
                </div>
              </li>
              <li style={{ display: 'flex', alignItems: 'flex-start', gap: '12px' }}>
                <HardDrive size={18} color="var(--blue-neon)" style={{ flexShrink: 0, marginTop: '2px' }} />
                <div>
                  <strong style={{ display: 'block', color: 'var(--text-primary)', fontSize: '0.9rem' }}>Conexión:</strong>
                  <span style={{ color: 'var(--text-secondary)', fontSize: '0.85rem' }}>Banda ancha estable para baja latencia</span>
                </div>
              </li>
            </ul>
          </div>
        </div>

        {/* Mandatory Official Disclaimer */}
        <div
          style={{
            maxWidth: '860px',
            margin: '0 auto',
            background: 'rgba(20, 28, 48, 0.4)',
            border: '1px solid rgba(255, 255, 255, 0.1)',
            borderRadius: '8px',
            padding: '16px 24px',
            display: 'flex',
            alignItems: 'center',
            gap: '12px',
            color: 'var(--text-secondary)',
            fontSize: '0.88rem'
          }}
        >
          <AlertTriangle size={20} color="var(--blue-neon)" style={{ flexShrink: 0 }} />
          <span>{serverConfig.requirementsNote}</span>
        </div>
      </div>
    </section>
  );
};

export default SystemRequirementsSection;
