/**
 * WOLFTEAM LATAM - Master Configuration
 * Centralized configuration file to manage server details, download links,
 * status endpoints, and community social channels.
 */

export const serverConfig = {
  // Brand & Identity
  serverName: "WOLFTEAM LATAM",
  shortName: "WT LATAM",
  slogan: "El combate comienza aquí.",
  metaTitle: "WolfTeam LATAM | Servidor Privado de WolfTeam",
  metaDescription: "Descubre WolfTeam LATAM, conoce el servidor, descarga el cliente y prepárate para entrar al campo de batalla.",
  
  // Official Game Download Link (Direct HTTPS via GitHub Releases - always latest)
  downloadUrl: "https://github.com/coxc4418-hue/wolfteam-latam-client/releases/latest/download/WolfTeam_Latam_Instalador.exe",
  launcherExecutable: "WolfTeam_Latam_Instalador.exe",
  targetOs: "Windows PC",
  downloadNote: "Descarga directa del instalador oficial v1.6.50 (.exe) con Launcher NEO y auto-actualizador incluido.",
  
  // Official Logo & Hero Assets
  logoUrl: "/logo.png",
  heroBgUrl: "/assets/fortress_hero.jpg",

  // Server Status & API Integration
  serverStatus: {
    currentStatus: "ONLINE",
    statusText: "Servidor Activo 24/7",
    maintenanceNotice: "Servidores en línea para toda la comunidad LATAM. El launcher se actualiza automáticamente con cada parche.",
    regionNode: "AWS US-East (Baja Latencia LATAM)",
    clientVersion: "v1.6.50 · Launcher NEO",
    apiEndpoint: null,
    isOnline: true
  },

  // Community & Social Links (Official active channels)
  socialLinks: {
    discord: "https://discord.gg/pns8p5Uepy",
    whatsapp: "https://chat.whatsapp.com/EZHpQt8nvk239OpiuhEUAa",
    tiktok: "https://www.tiktok.com/@wolfteam.latam?_r=1&_t=ZS-9ABDtLcIVD0",
    facebook: "https://discord.gg/pns8p5Uepy", // Redirects to official Discord community
    community: "https://discord.gg/pns8p5Uepy"
  },

  // Game Modes (Presented as classic references, server rotation may vary)
  modesNote: "Modos clásicos de WolfTeam. La disponibilidad de cada modo depende de la configuración y rotación activa del servidor.",

  // System Requirements Disclaimer
  requirementsNote: "Los requisitos pueden variar según la versión del cliente. Consulta las indicaciones proporcionadas con el launcher. Los datos expuestos son únicamente referencia del juego."
};

export default serverConfig;
