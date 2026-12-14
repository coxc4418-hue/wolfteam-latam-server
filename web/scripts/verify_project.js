import fs from 'fs';
import path from 'path';
import { fileURLToPath } from 'url';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const rootDir = path.resolve(__dirname, '..');

console.log('====================================================');
console.log('   WOLFTEAM LATAM - AUTOMATED PROJECT VERIFICATION   ');
console.log('====================================================\n');

let errors = 0;
let warnings = 0;

function assert(condition, message) {
  if (!condition) {
    console.error(`❌ FAIL: ${message}`);
    errors++;
  } else {
    console.log(`✅ PASS: ${message}`);
  }
}

// 1. Verify exact Google Drive link
const expectedDownloadUrl = 'https://drive.google.com/file/d/1P1euwYOTph_bMexc6j5vF8I4ZhJHpzNY/view?usp=sharing';
const serverConfigContent = fs.readFileSync(path.join(rootDir, 'src', 'config', 'serverConfig.js'), 'utf8');

assert(
  serverConfigContent.includes(expectedDownloadUrl),
  `serverConfig.js contains EXACT Google Drive download URL`
);

// 2. Verify all sections and components exist
const requiredFiles = [
  'src/components/Navbar.jsx',
  'src/components/Logo.jsx',
  'src/components/ServerStatusWidget.jsx',
  'src/sections/HeroSection.jsx',
  'src/sections/ServerAboutSection.jsx',
  'src/sections/WhyPlaySection.jsx',
  'src/sections/HumanVsWolfSection.jsx',
  'src/sections/HowToInstallSection.jsx',
  'src/sections/GameModesSection.jsx',
  'src/sections/ControlsSection.jsx',
  'src/sections/SystemRequirementsSection.jsx',
  'src/sections/FaqSection.jsx',
  'src/sections/CommunitySection.jsx',
  'src/sections/FinalCtaSection.jsx',
  'src/sections/FooterSection.jsx',
  'src/index.css',
  'index.html',
  'public/favicon.svg',
  'public/assets/hero_bg.jpg',
  'public/assets/human_soldier.jpg',
  'public/assets/werewolf_beast.jpg',
  'public/assets/tactical_arena.jpg'
];

requiredFiles.forEach(file => {
  const fullPath = path.join(rootDir, file);
  assert(fs.existsSync(fullPath), `Required file exists: ${file}`);
});

// 3. Verify HTML SEO tags
const indexHtml = fs.readFileSync(path.join(rootDir, 'index.html'), 'utf8');
assert(indexHtml.includes('<title>WolfTeam LATAM | Servidor Privado de WolfTeam</title>'), 'index.html title matches specification');
assert(indexHtml.includes('name="viewport" content="width=device-width, initial-scale=1.0"'), 'index.html has responsive viewport meta tag');
assert(indexHtml.includes('Orbitron') && indexHtml.includes('Rajdhani'), 'index.html imports Google Fonts Orbitron & Rajdhani');

// 4. Verify CSS responsive breakpoints
const indexCss = fs.readFileSync(path.join(rootDir, 'src', 'index.css'), 'utf8');
assert(indexCss.includes('@media (max-width: 768px)'), 'index.css contains tablet/mobile media query (768px)');
assert(indexCss.includes('@media (max-width: 640px)'), 'index.css contains small mobile media query (640px)');
assert(indexCss.includes('overflow-x: hidden'), 'index.css prevents horizontal scrollbar with overflow-x: hidden');

// 5. Verify Launcher note
assert(serverConfigContent.includes('WolfTeamLauncher.exe'), 'serverConfig mentions WolfTeamLauncher.exe');

console.log('\n----------------------------------------------------');
if (errors === 0) {
  console.log('🎉 ALL AUTOMATED CHECKS PASSED SUCCESSFULLY!');
} else {
  console.error(`💥 Verification completed with ${errors} error(s).`);
  process.exit(1);
}
