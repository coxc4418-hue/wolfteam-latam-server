import React, { useState } from 'react';
import { serverConfig } from '../config/serverConfig';

/**
 * Logo Component for WOLFTEAM LATAM
 * Respects exact proportions, transparent backgrounds,
 * and adds an electric blue illumination aura via pure CSS.
 * 
 * Provides an elegant tactical fallback if the official image
 * is being loaded or hasn't yet been placed at public/logo.png.
 */
export const Logo = ({ size = 'medium', className = '', showSubtitle = true }) => {
  const [imageError, setImageError] = useState(false);

  const sizeStyles = {
    small: {
      height: '48px',
      maxHeight: '52px',
      fontSize: '1.1rem',
      iconSize: '32px',
    },
    medium: {
      height: '70px',
      maxHeight: '80px',
      fontSize: '1.45rem',
      iconSize: '44px',
    },
    large: {
      height: '140px',
      maxHeight: '160px',
      fontSize: '2.5rem',
      iconSize: '84px',
    },
    hero: {
      height: 'clamp(150px, 22vw, 220px)',
      maxHeight: '230px',
      fontSize: 'clamp(2rem, 5vw, 3.4rem)',
      iconSize: '100px',
    }
  };

  const currentSize = sizeStyles[size] || sizeStyles.medium;

  return (
    <div 
      className={`wt-logo-wrapper ${className}`}
      style={{
        display: 'inline-flex',
        alignItems: 'center',
        gap: size === 'hero' ? '20px' : '12px',
        userSelect: 'none',
        position: 'relative'
      }}
    >
      {!imageError && serverConfig.logoUrl ? (
        <img
          src={serverConfig.logoUrl}
          alt="WOLFTEAM LATAM"
          onError={() => setImageError(true)}
          style={{
            height: currentSize.height,
            maxHeight: currentSize.maxHeight,
            width: 'auto',
            objectFit: 'contain',
            filter: 'drop-shadow(0 0 16px rgba(0, 102, 255, 0.75)) drop-shadow(0 0 32px rgba(0, 240, 255, 0.4))',
            transition: 'filter 0.3s ease, transform 0.3s ease',
            display: 'block'
          }}
        />
      ) : (
        /* High-Impact Tactical Emblem Badge Fallback */
        <div 
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: size === 'hero' ? '18px' : '10px'
          }}
        >
          {/* Cyber Wolf Head Icon SVG */}
          <div
            style={{
              width: currentSize.iconSize,
              height: currentSize.iconSize,
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center',
              position: 'relative',
              filter: 'drop-shadow(0 0 16px rgba(0, 102, 255, 0.8)) drop-shadow(0 0 28px rgba(0, 240, 255, 0.45))'
            }}
          >
            <svg 
              viewBox="0 0 100 100" 
              fill="none" 
              xmlns="http://www.w3.org/2000/svg"
              style={{ width: '100%', height: '100%' }}
            >
              {/* Outer Hex / Shield */}
              <polygon 
                points="50,4 88,26 88,74 50,96 12,74 12,26" 
                stroke="#0051ff" 
                strokeWidth="3.5" 
                fill="rgba(5, 12, 26, 0.85)"
              />
              {/* Wolf Angular Silhouette */}
              <path 
                d="M50 16 L68 38 L80 34 L72 58 L60 66 L50 82 L40 66 L28 58 L20 34 L32 38 Z" 
                fill="#001438" 
                stroke="#00f0ff" 
                strokeWidth="3" 
                strokeLinejoin="round"
              />
              {/* Glowing Wolf Eyes */}
              <polygon points="40,42 45,46 38,47" fill="#00f0ff" />
              <polygon points="60,42 55,46 62,47" fill="#00f0ff" />
              {/* Muzzle lines */}
              <line x1="50" y1="56" x2="50" y2="70" stroke="#00f0ff" strokeWidth="2.5" strokeLinecap="round" />
              <line x1="42" y1="62" x2="58" y2="62" stroke="#0066ff" strokeWidth="2" strokeLinecap="round" />
            </svg>
          </div>

          {/* Typography */}
          <div style={{ display: 'flex', flexDirection: 'column', lineHeight: 1 }}>
            <span
              style={{
                fontFamily: 'var(--font-display)',
                fontWeight: 900,
                fontSize: currentSize.fontSize,
                letterSpacing: '0.08em',
                background: 'linear-gradient(180deg, #ffffff 20%, #9bc2ff 75%, #00f0ff 100%)',
                WebkitBackgroundClip: 'text',
                WebkitTextFillColor: 'transparent',
                textShadow: '0 0 20px rgba(0, 102, 255, 0.4)',
                whiteSpace: 'nowrap'
              }}
            >
              WOLFTEAM
            </span>
            <div 
              style={{ 
                display: 'flex', 
                alignItems: 'center', 
                gap: '8px', 
                marginTop: size === 'hero' ? '4px' : '2px' 
              }}
            >
              <span
                style={{
                  fontFamily: 'var(--font-tactical)',
                  fontWeight: 800,
                  fontSize: size === 'hero' ? '1.5rem' : size === 'large' ? '1.1rem' : '0.85rem',
                  letterSpacing: '0.28em',
                  color: 'var(--blue-neon)',
                  textShadow: '0 0 12px rgba(0, 240, 255, 0.7)',
                }}
              >
                LATAM
              </span>
              {showSubtitle && size === 'hero' && (
                <span 
                  style={{
                    fontSize: '0.75rem',
                    color: 'var(--text-muted)',
                    fontFamily: 'var(--font-tactical)',
                    letterSpacing: '0.1em'
                  }}
                >
                  OFFICIAL PRIVATE SERVER
                </span>
              )}
            </div>
          </div>
        </div>
      )}
    </div>
  );
};

export default Logo;
