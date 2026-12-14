import React, { useState } from 'react';
import { serverConfig } from '../config/serverConfig';
import { ChevronDown, HelpCircle, ShieldAlert, CheckCircle2 } from 'lucide-react';

export const FaqSection = () => {
  const [openIndex, setOpenIndex] = useState(0);

  const faqItems = [
    {
      question: '¿Qué es WolfTeam LATAM?',
      answer: 'WolfTeam LATAM es un proyecto de servidor privado y comunitario creado para reunir a los jugadores de Latinoamérica que desean revivir la intensidad, las transformaciones y la esencia competitiva de este mítico shooter en su PC.'
    },
    {
      question: '¿Cómo descargo el juego?',
      answer: `Para descargar el juego de forma segura, utiliza exclusivamente el botón oficial de descarga directa disponible en esta página web, el cual descarga el instalador oficial (${serverConfig.launcherExecutable}) en su versión más reciente (${serverConfig.serverStatus.clientVersion}).`
    },
    {
      question: '¿Cómo instalo el juego y creo mi cuenta?',
      answer: `Descarga el instalador oficial (.exe), haz doble clic y sigue el asistente guiado. Al terminar, abre el acceso directo "WolfTeam Latam" en tu escritorio y pulsa "CREAR CUENTA" dentro del launcher: tu cuenta queda activa al instante y los parches futuros se descargan automáticamente.`
    },
    {
      question: '¿Debo ejecutar el instalador como administrador?',
      answer: `Normalmente basta con hacer doble clic. Si Windows solicita permisos de usuario o muestra una advertencia preventiva, selecciona "Ejecutar como administrador" o "Ejecutar de todas formas" para completar la instalación sin problemas.`
    },
    {
      question: '¿Puedo jugar desde Windows?',
      answer: 'Sí. El cliente de WolfTeam LATAM está diseñado específicamente para sistemas operativos Windows PC (Windows 7, 8, 10 y 11).'
    },
    {
      question: '¿Puedo jugar desde mi celular (Android o iPhone)?',
      answer: 'Sí, mediante juego remoto desde tu PC Windows encendida usando Steam Link o Sunshine + Moonlight a 60 FPS, con controles táctiles o mando Bluetooth. Revisa la sección "Juega desde tu Celular" en esta misma página para la guía paso a paso.'
    },
    {
      question: '¿Necesito instalar algo más?',
      answer: 'Generalmente no se requiere software adicional externo. El instalador y el launcher se encargan de configurar los componentes necesarios para iniciar la partida. Si tu versión requiere paquetes adicionales como DirectX o Visual C++, el instalador te lo indicará.'
    },
    {
      question: '¿Qué hago si el juego no inicia?',
      answer: (
        <div>
          <p style={{ marginBottom: '10px' }}>Te recomendamos seguir estos pasos básicos de solución de problemas:</p>
          <ol style={{ paddingLeft: '20px', display: 'flex', flexDirection: 'column', gap: '6px' }}>
            <li>Cierra completamente el juego y verifica en el Administrador de Tareas que no queden procesos residuales.</li>
            <li>Haz clic derecho sobre <strong>{serverConfig.launcherExecutable}</strong> y selecciona <strong>"Ejecutar como administrador"</strong>.</li>
            <li>Comprueba que todos los archivos se hayan descargado e instalado completamente en tu disco duro.</li>
            <li>Revisa si tu software de antivirus o Firewall de Windows está bloqueando la conexión del launcher y agrégalo a la lista de excepciones si es necesario.</li>
            <li>Consulta a los canales de la comunidad o soporte del servidor para asistencia técnica.</li>
          </ol>
        </div>
      )
    },
    {
      question: '¿Puedo jugar con mis amigos?',
      answer: '¡Por supuesto! Uno de los principales objetivos de WolfTeam LATAM es volver a unir a los clanes y grupos de amigos de toda la región para competir en partidas multijugador, torneos y combates amistosos.'
    },
    {
      question: '¿Es gratuito?',
      answer: 'Consulta las condiciones y especificaciones actuales del servidor directamente a través de los canales de la comunidad.'
    },
    {
      question: '¿Dónde puedo recibir noticias y novedades?',
      answer: 'Puedes mantenerte al día sobre fechas de torneos, actualizaciones del launcher y eventos a través de nuestras secciones de comunidad y redes sociales oficiales en los enlaces al pie de la página.'
    }
  ];

  const toggleFaq = (index) => {
    setOpenIndex(openIndex === index ? -1 : index);
  };

  return (
    <section id="faq" className="section-wrapper" style={{ position: 'relative' }}>
      <div className="container">
        {/* Header */}
        <div className="section-header">
          <div className="section-badge">
            <span className="section-badge-dot" />
            <span>CENTRO DE AYUDA</span>
          </div>
          <h2 className="section-title">
            PREGUNTAS <span className="text-gradient-blue">FRECUENTES</span>
          </h2>
          <p className="section-description">
            Todo lo que necesitas saber sobre la descarga, instalación y funcionamiento del servidor de WolfTeam LATAM.
          </p>
        </div>

        {/* Accordions */}
        <div style={{ maxWidth: '880px', margin: '0 auto', display: 'flex', flexDirection: 'column', gap: '14px' }}>
          {faqItems.map((item, index) => {
            const isOpen = openIndex === index;
            return (
              <div
                key={item.question}
                style={{
                  background: isOpen ? 'rgba(12, 20, 38, 0.88)' : 'rgba(8, 13, 24, 0.65)',
                  border: isOpen ? '1px solid rgba(0, 102, 255, 0.5)' : '1px solid var(--metal-border)',
                  borderRadius: '10px',
                  overflow: 'hidden',
                  transition: 'all 0.25s ease',
                  boxShadow: isOpen ? '0 8px 24px rgba(0, 0, 0, 0.5)' : 'none'
                }}
              >
                <button
                  onClick={() => toggleFaq(index)}
                  style={{
                    width: '100%',
                    padding: '22px 26px',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'space-between',
                    gap: '16px',
                    background: 'transparent',
                    border: 'none',
                    color: isOpen ? 'var(--blue-neon)' : 'var(--text-white)',
                    fontFamily: 'var(--font-tactical)',
                    fontSize: '1.18rem',
                    fontWeight: 700,
                    letterSpacing: '0.04em',
                    textAlign: 'left',
                    cursor: 'pointer',
                    transition: 'color 0.2s ease'
                  }}
                  aria-expanded={isOpen}
                >
                  <span style={{ display: 'flex', alignItems: 'center', gap: '12px' }}>
                    <HelpCircle size={18} color={isOpen ? 'var(--blue-neon)' : 'var(--text-muted)'} style={{ flexShrink: 0 }} />
                    {item.question}
                  </span>
                  <ChevronDown
                    size={20}
                    style={{
                      transform: isOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                      transition: 'transform 0.3s cubic-bezier(0.16, 1, 0.3, 1)',
                      color: isOpen ? 'var(--blue-neon)' : 'var(--text-muted)',
                      flexShrink: 0
                    }}
                  />
                </button>

                {isOpen && (
                  <div
                    style={{
                      padding: '0 26px 22px 56px',
                      color: 'var(--text-secondary)',
                      fontSize: '0.96rem',
                      lineHeight: 1.65,
                      borderTop: '1px solid rgba(255, 255, 255, 0.04)',
                      paddingTop: '16px'
                    }}
                  >
                    {item.answer}
                  </div>
                )}
              </div>
            );
          })}
        </div>
      </div>
    </section>
  );
};

export default FaqSection;
