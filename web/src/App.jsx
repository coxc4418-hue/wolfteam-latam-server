import React from 'react';
import Navbar from './components/Navbar';
import HeroSection from './sections/HeroSection';
import ServerAboutSection from './sections/ServerAboutSection';
import WhyPlaySection from './sections/WhyPlaySection';
import HumanVsWolfSection from './sections/HumanVsWolfSection';
import HowToInstallSection from './sections/HowToInstallSection';
import GameModesSection from './sections/GameModesSection';
import ControlsSection from './sections/ControlsSection';
import MobilePlaySection from './sections/MobilePlaySection';
import SystemRequirementsSection from './sections/SystemRequirementsSection';
import FaqSection from './sections/FaqSection';
import CommunitySection from './sections/CommunitySection';
import FinalCtaSection from './sections/FinalCtaSection';
import FooterSection from './sections/FooterSection';

export function App() {
  return (
    <div className="wolfteam-app" style={{ minHeight: '100vh', display: 'flex', flexDirection: 'column' }}>
      {/* Top Sticky Navigation */}
      <Navbar />

      {/* Main Content Sections */}
      <main style={{ flex: 1 }}>
        <HeroSection />
        <ServerAboutSection />
        <WhyPlaySection />
        <HumanVsWolfSection />
        <HowToInstallSection />
        <GameModesSection />
        <ControlsSection />
        <MobilePlaySection />
        <SystemRequirementsSection />
        <FaqSection />
        <CommunitySection />
        <FinalCtaSection />
      </main>

      {/* Footer */}
      <FooterSection />
    </div>
  );
}

export default App;
