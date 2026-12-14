import React, { useState, useEffect } from 'react';
import { serverConfig } from '../config/serverConfig';
import { Server, Activity, Wifi, Shield, RefreshCw } from 'lucide-react';

export const ServerStatusWidget = () => {
  const [statusData, setStatusData] = useState({
    state: serverConfig.serverStatus.currentStatus || 'UPCOMING',
    statusText: serverConfig.serverStatus.statusText || 'Consulta próximamente',
    playersOnline: null,
    ping: '-- ms',
    region: serverConfig.serverStatus.regionNode,
    version: serverConfig.serverStatus.clientVersion,
    isChecking: false
  });

  // Ready for backend API integration
  useEffect(() => {
    if (serverConfig.serverStatus.apiEndpoint) {
      setStatusData(prev => ({ ...prev, isChecking: true }));
      fetch(serverConfig.serverStatus.apiEndpoint)
        .then(res => res.json())
        .then(data => {
          setStatusData({
            state: data.online ? 'ONLINE' : 'OFFLINE',
            statusText: data.online ? 'En Línea' : 'Fuera de Línea',
            playersOnline: data.playersCount || null,
            ping: data.ping ? `${data.ping} ms` : '32 ms',
            region: data.region || serverConfig.serverStatus.regionNode,
            version: data.version || serverConfig.serverStatus.clientVersion,
            isChecking: false
          });
        })
        .catch(() => {
          setStatusData(prev => ({
            ...prev,
            state: 'UPCOMING',
            statusText: 'Consulta próximamente',
            isChecking: false
          }));
        });
    }
  }, []);

  const getStatusBadge = () => {
    switch (statusData.state) {
      case 'ONLINE':
        return {
          color: '#10b981',
          bg: 'rgba(16, 185, 129, 0.15)',
          border: 'rgba(16, 185, 129, 0.4)',
          text: '🟢 EN LÍNEA'
        };
      case 'OFFLINE':
        return {
          color: '#ef4444',
          bg: 'rgba(239, 68, 68, 0.15)',
          border: 'rgba(239, 68, 68, 0.4)',
          text: '🔴 FUERA DE LÍNEA'
        };
      case 'MAINTENANCE':
        return {
          color: '#f59e0b',
          bg: 'rgba(245, 158, 11, 0.15)',
          border: 'rgba(245, 158, 11, 0.4)',
          text: '🟡 MANTENIMIENTO'
        };
      case 'UPCOMING':
      default:
        return {
          color: 'var(--blue-neon)',
          bg: 'rgba(0, 240, 255, 0.15)',
          border: 'rgba(0, 240, 255, 0.4)',
          text: '🔷 EN PREPARACIÓN'
        };
    }
  };

  const badge = getStatusBadge();

  return (
    <div
      style={{
        maxWidth: '880px',
        margin: '0 auto',
        background: 'rgba(8, 14, 28, 0.85)',
        border: '1px solid rgba(0, 102, 255, 0.3)',
        borderRadius: '14px',
        padding: '24px 30px',
        boxShadow: '0 12px 30px rgba(0, 0, 0, 0.6), inset 0 1px 0 rgba(255, 255, 255, 0.05)',
        backdropFilter: 'blur(12px)'
      }}
    >
      {/* Top HUD Line */}
      <div
        style={{
          display: 'flex',
          flexWrap: 'wrap',
          alignItems: 'center',
          justifyContent: 'space-between',
          gap: '16px',
          marginBottom: '20px',
          paddingBottom: '16px',
          borderBottom: '1px solid rgba(255, 255, 255, 0.08)'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', gap: '10px' }}>
          <Server size={20} color="var(--blue-neon)" />
          <span
            style={{
              fontFamily: 'var(--font-tactical)',
              fontSize: '1.05rem',
              fontWeight: 800,
              letterSpacing: '0.1em',
              color: 'var(--text-white)'
            }}
          >
            SERVER STATUS · HUD MONITOR
          </span>
        </div>

        {/* Status Indicator Pill */}
        <div
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: '8px',
            background: badge.bg,
            border: `1px solid ${badge.border}`,
            padding: '5px 14px',
            borderRadius: '9999px',
            fontFamily: 'var(--font-tactical)',
            fontSize: '0.85rem',
            fontWeight: 800,
            letterSpacing: '0.08em',
            color: badge.color
          }}
        >
          <span>{badge.text}</span>
        </div>
      </div>

      {/* Status Details Grid */}
      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fit, minmax(180px, 1fr))',
          gap: '18px'
        }}
      >
        {/* Node Location */}
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
            Región Servidor
          </span>
          <span style={{ fontFamily: 'var(--font-tactical)', fontWeight: 700, fontSize: '0.98rem', color: 'var(--text-primary)', marginTop: '2px' }}>
            {statusData.region}
          </span>
        </div>

        {/* State Label */}
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
            Disponibilidad
          </span>
          <span style={{ fontFamily: 'var(--font-tactical)', fontWeight: 700, fontSize: '0.98rem', color: 'var(--blue-neon)', marginTop: '2px' }}>
            {statusData.statusText}
          </span>
        </div>

        {/* Client Version */}
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
            Versión Launcher
          </span>
          <span style={{ fontFamily: 'var(--font-tactical)', fontWeight: 700, fontSize: '0.98rem', color: 'var(--text-primary)', marginTop: '2px' }}>
            {statusData.version}
          </span>
        </div>

        {/* Latency / Ping */}
        <div style={{ display: 'flex', flexDirection: 'column' }}>
          <span style={{ fontSize: '0.78rem', color: 'var(--text-muted)', textTransform: 'uppercase', letterSpacing: '0.05em' }}>
            Latencia Estimada
          </span>
          <span style={{ fontFamily: 'var(--font-tactical)', fontWeight: 700, fontSize: '0.98rem', color: 'var(--text-primary)', marginTop: '2px' }}>
            {statusData.ping}
          </span>
        </div>
      </div>

      {/* Info notice */}
      <div
        style={{
          marginTop: '18px',
          paddingTop: '12px',
          borderTop: '1px solid rgba(255, 255, 255, 0.05)',
          display: 'flex',
          alignItems: 'center',
          gap: '8px',
          fontSize: '0.8rem',
          color: 'var(--text-muted)'
        }}
      >
        <Shield size={14} color="var(--blue-neon)" />
        <span>{serverConfig.serverStatus.maintenanceNotice}</span>
      </div>
    </div>
  );
};

export default ServerStatusWidget;
