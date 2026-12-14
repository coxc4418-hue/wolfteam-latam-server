import React, { useState, useEffect } from 'react';
import { Logo } from './Logo';
import { serverConfig } from '../config/serverConfig';
import { Download, Menu, X, Shield, Terminal } from 'lucide-react';

export const Navbar = () => {
  const [isScrolled, setIsScrolled] = useState(false);
  const [mobileMenuOpen, setMobileMenuOpen] = useState(false);

  useEffect(() => {
    const handleScroll = () => {
      if (window.scrollY > 40) {
        setIsScrolled(true);
      } else {
        setIsScrolled(false);
      }
    };
    window.addEventListener('scroll', handleScroll, { passive: true });
    return () => window.removeEventListener('scroll', handleScroll);
  }, []);

  const navLinks = [
    { label: 'INICIO', href: '#hero' },
    { label: 'SERVIDOR', href: '#servidor' },
    { label: 'CÓMO JUGAR', href: '#como-jugar' },
    { label: 'MODOS', href: '#modos' },
    { label: 'MÓVIL', href: '#jugar-en-celular' },
    { label: 'FAQ', href: '#faq' },
  ];

  const handleLinkClick = () => {
    setMobileMenuOpen(false);
  };

  return (
    <header
      style={{
        position: 'fixed',
        top: 0,
        left: 0,
        width: '100%',
        zIndex: 1000,
        transition: 'all 0.35s cubic-bezier(0.16, 1, 0.3, 1)',
        backgroundColor: isScrolled ? 'rgba(5, 8, 16, 0.88)' : 'transparent',
        backdropFilter: isScrolled ? 'blur(16px)' : 'none',
        WebkitBackdropFilter: isScrolled ? 'blur(16px)' : 'none',
        borderBottom: isScrolled ? '1px solid rgba(0, 102, 255, 0.2)' : '1px solid transparent',
        boxShadow: isScrolled ? '0 10px 30px rgba(0, 0, 0, 0.6)' : 'none'
      }}
    >
      <div 
        className="container"
        style={{
          height: 'var(--nav-height)',
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between'
        }}
      >
        {/* Brand Logo */}
        <a 
          href="#hero" 
          style={{ textDecoration: 'none' }}
          aria-label="WolfTeam LATAM Inicio"
        >
          <Logo size="small" showSubtitle={false} />
        </a>

        {/* Desktop Navigation Links */}
        <nav 
          style={{
            display: 'flex',
            alignItems: 'center',
            gap: '32px'
          }}
          className="desktop-nav"
        >
          {navLinks.map((link) => (
            <a
              key={link.label}
              href={link.href}
              style={{
                color: 'var(--text-secondary)',
                fontFamily: 'var(--font-tactical)',
                fontSize: '1rem',
                fontWeight: 700,
                letterSpacing: '0.08em',
                textDecoration: 'none',
                position: 'relative',
                transition: 'color 0.2s ease',
                padding: '8px 0'
              }}
              onMouseEnter={(e) => {
                e.currentTarget.style.color = 'var(--blue-neon)';
              }}
              onMouseLeave={(e) => {
                e.currentTarget.style.color = 'var(--text-secondary)';
              }}
            >
              {link.label}
            </a>
          ))}

          {/* Standout Download CTA Button */}
          <a
            href={serverConfig.downloadUrl}
            target="_blank"
            rel="noopener noreferrer"
            className="btn-primary"
            style={{
              padding: '10px 22px',
              fontSize: '0.95rem',
              borderRadius: '6px',
              gap: '8px'
            }}
            aria-label="Descargar cliente WolfTeam LATAM"
          >
            <Download size={16} strokeWidth={2.5} />
            <span>DESCARGAR</span>
          </a>
        </nav>

        {/* Mobile Hamburger Toggle */}
        <button
          onClick={() => setMobileMenuOpen(!mobileMenuOpen)}
          className="mobile-menu-btn"
          aria-label={mobileMenuOpen ? 'Cerrar menú' : 'Abrir menú'}
          style={{
            display: 'none',
            background: 'rgba(14, 22, 40, 0.8)',
            border: '1px solid rgba(0, 102, 255, 0.4)',
            color: 'var(--blue-neon)',
            padding: '8px',
            borderRadius: '6px',
            cursor: 'pointer'
          }}
        >
          {mobileMenuOpen ? <X size={24} /> : <Menu size={24} />}
        </button>
      </div>

      {/* Mobile Drawer Menu */}
      {mobileMenuOpen && (
        <div
          style={{
            position: 'fixed',
            top: 'var(--nav-height)',
            left: 0,
            width: '100%',
            height: 'calc(100vh - var(--nav-height))',
            background: 'rgba(5, 8, 16, 0.97)',
            backdropFilter: 'blur(20px)',
            borderTop: '1px solid rgba(0, 102, 255, 0.3)',
            display: 'flex',
            flexDirection: 'column',
            padding: '32px 24px',
            gap: '24px',
            zIndex: 999
          }}
        >
          {navLinks.map((link) => (
            <a
              key={link.label}
              href={link.href}
              onClick={handleLinkClick}
              style={{
                color: 'var(--text-primary)',
                fontFamily: 'var(--font-tactical)',
                fontSize: '1.4rem',
                fontWeight: 700,
                letterSpacing: '0.1em',
                textDecoration: 'none',
                padding: '12px 0',
                borderBottom: '1px solid rgba(255, 255, 255, 0.06)'
              }}
            >
              {link.label}
            </a>
          ))}

          <a
            href={serverConfig.downloadUrl}
            target="_blank"
            rel="noopener noreferrer"
            onClick={handleLinkClick}
            className="btn-primary"
            style={{
              marginTop: '12px',
              padding: '16px',
              width: '100%',
              justifyContent: 'center'
            }}
          >
            <Download size={20} />
            <span>DESCARGAR CLIENTE</span>
          </a>

          <div
            style={{
              marginTop: 'auto',
              paddingTop: '20px',
              borderTop: '1px solid rgba(255, 255, 255, 0.08)',
              color: 'var(--text-muted)',
              fontSize: '0.85rem',
              display: 'flex',
              alignItems: 'center',
              gap: '8px'
            }}
          >
            <Shield size={14} color="var(--blue-neon)" />
            <span>WolfTeam LATAM · Windows PC</span>
          </div>
        </div>
      )}

      {/* Responsive Style Overrides */}
      <style>{`
        @media (max-width: 900px) {
          .desktop-nav {
            display: none !important;
          }
          .mobile-menu-btn {
            display: flex !important;
          }
        }
      `}</style>
    </header>
  );
};

export default Navbar;
