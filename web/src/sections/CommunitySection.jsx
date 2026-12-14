import React from 'react';
import { serverConfig } from '../config/serverConfig';
import { ServerStatusWidget } from '../components/ServerStatusWidget';
import { MessageSquare, Share2, Users, Flame, ExternalLink, Globe } from 'lucide-react';

export const CommunitySection = () => {
  const socialChannels = [
    {
      name: 'Discord',
      url: serverConfig.socialLinks.discord,
      description: 'Canal oficial para chat de voz, anuncios de torneos, soporte y búsqueda de clan.',
      icon: MessageSquare,
      badge: 'OFICIAL',
      color: '#5865F2',
      btnText: 'UNIRSE A DISCORD'
    },
    {
      name: 'WhatsApp',
      url: serverConfig.socialLinks.whatsapp,
      description: 'Grupo y comunidad de WhatsApp para noticias directas, avisos de salas y chat con jugadores.',
      icon: Users,
      badge: 'COMUNIDAD',
      color: '#25D366',
      btnText: 'ENTRAR A WHATSAPP'
    },
    {
      name: 'TikTok',
      url: serverConfig.socialLinks.tiktok,
      description: 'Sigue nuestra cuenta oficial de TikTok para ver las mejores jugadas, transformaciones y clips.',
      icon: Flame,
      badge: 'VIDEOS & CLIPS',
      color: '#00F2FE',
      btnText: 'SEGUIR EN TIKTOK'
    }
  ];

  return (
    <section id="comunidad" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">
        
        {/* HUD Server Status Widget Display */}
        <div style={{ marginBottom: '80px' }}>
          <ServerStatusWidget />
        </div>

        {/* Section Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>ÚNETE A LAS FILAS</span>
          </div>
          <h2 className="section-title">
            LA BATALLA <span className="text-gradient-blue">NO TERMINA AQUÍ</span>
          </h2>
          <p className="section-description">
            Forma parte de la comunidad de WolfTeam más activa de Latinoamérica. Comparte tácticas, recluta miembros para tu clan y participa en partidas organizadas.
          </p>
        </div>

        {/* Community Channels Grid */}
        <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(280px, 1fr))', gap: '24px' }}>
          {socialChannels.map((channel) => {
            const Icon = channel.icon;
            const isPlaceholder = channel.url.includes('_URL');
            
            return (
              <div
                key={channel.name}
                className="tactical-card"
                style={{
                  display: 'flex',
                  flexDirection: 'column',
                  padding: '28px 24px',
                  background: 'rgba(8, 14, 26, 0.85)',
                  border: '1px solid rgba(0, 102, 255, 0.25)'
                }}
              >
                {/* Header */}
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
                      width: '46px',
                      height: '46px',
                      borderRadius: '10px',
                      background: 'rgba(0, 102, 255, 0.12)',
                      border: '1px solid rgba(0, 240, 255, 0.25)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center',
                      color: 'var(--blue-neon)'
                    }}
                  >
                    <Icon size={22} />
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
                    {channel.badge}
                  </span>
                </div>

                {/* Name */}
                <h3
                  style={{
                    fontSize: '1.3rem',
                    marginBottom: '10px',
                    letterSpacing: '0.04em'
                  }}
                >
                  {channel.name}
                </h3>

                {/* Description */}
                <p
                  style={{
                    color: 'var(--text-secondary)',
                    fontSize: '0.9rem',
                    lineHeight: 1.55,
                    marginBottom: '24px',
                    marginTop: 'auto'
                  }}
                >
                  {channel.description}
                </p>

                {/* Link Button */}
                <a
                  href={channel.url}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="btn-secondary"
                  style={{
                    padding: '12px 18px',
                    fontSize: '0.92rem',
                    width: '100%',
                    justifyContent: 'center',
                    gap: '8px'
                  }}
                >
                  <span>{channel.btnText || `ENTRAR A ${channel.name.toUpperCase()}`}</span>
                  <ExternalLink size={14} />
                </a>
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};

export default CommunitySection;
