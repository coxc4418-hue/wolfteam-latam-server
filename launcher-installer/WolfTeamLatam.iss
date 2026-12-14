; WolfTeam Latam - Instalador Oficial (Inno Setup 6)
; Generado automaticamente desde manifest.txt (v1.6.49)
; Compilar:
;   "%LOCALAPPDATA%\Programs\Inno Setup 6\ISCC.exe" WolfTeamLatam.iss

#define AppName "WolfTeam Latam"
#define AppVersion "1.6.50"
#define Src "C:\Users\Usuario\Desktop\WolfTeam"

[Setup]
AppId={{6A1C9E52-7B3D-4F0A-9C41-57E2B8D3A0F1}
AppName={#AppName}
AppVersion={#AppVersion}
AppVerName={#AppName} {#AppVersion}
AppPublisher=WolfTeam Latam
AppPublisherURL=https://wolfteam-latam.web.app
VersionInfoVersion=1.6.50.0
VersionInfoProductName={#AppName}
VersionInfoDescription=Instalador Oficial de {#AppName} (v1.6.50)
DefaultDirName={autopf}\{#AppName}
DefaultGroupName={#AppName}
DisableProgramGroupPage=yes
PrivilegesRequired=lowest
OutputDir=C:\Users\Usuario\Desktop\WTServer\Instalador
OutputBaseFilename=WolfTeam_Latam_Instalador
SetupIconFile={#Src}\wolfteam_latam.ico
UninstallDisplayIcon={app}\wolfteam_latam.ico
UninstallDisplayName={#AppName}
WizardStyle=modern
WizardImageFile=wizard_big.bmp
WizardSmallImageFile=wizard_small.bmp
Compression=lzma2/fast
SolidCompression=no
LZMANumBlockThreads=4
CloseApplications=yes
RestartApplications=no
ArchitecturesAllowed=x64compatible
ArchitecturesInstallIn64BitMode=x64compatible
ShowLanguageDialog=no

[Languages]
Name: "es"; MessagesFile: "compiler:Languages\Spanish.isl"

[Dirs]
Name: "{app}\Profiles"
Name: "{app}\ScreenShot"

[Files]
Source: "{#Src}\Profiles\Default.prf"; DestDir: "{app}\Profiles"; Flags: onlyifdoesntexist
Source: "{#Src}\Profiles\Player.txt"; DestDir: "{app}\Profiles"; Flags: onlyifdoesntexist
Source: "{#Src}\ACDC.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Aeria_web.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Buddy2.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\BugTrap.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\LEEME - COMO JUGAR.txt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Launcher.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Launcher.ini"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\LauncherEnc.xfs"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Launcher_nopatch.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Launcher_nopatch.ini"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\MFC71.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Replacer.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\ServerDir.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\SndDrv.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Uploader.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\WolfTeam Latam.exe"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\WolfTeamLauncher.bat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\WolfTeamLauncher.ps1"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\WolfTeamUS.ini"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Wolfteam.bin"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Wolfteam.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Wolfteam.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\Wolfteam_web.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\actualizador.ps1"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\apf001.sys"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\apl001.sys"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\atl100.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\avital\AXCMN_DRVMAIN.XSE"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\AXUP\update.u"; DestDir: "{app}\avital\AXUP"; Flags: ignoreversion
Source: "{#Src}\avital\ApexProgress.da_"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\ApexProgress.dat"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\ApexProgress.exe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\BackGround.jpg"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\Config.ini"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\LoadSysControl.da_"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\LoadSysControl.dat"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\LoadSysControl.exe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\SysControl.lua"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\SysDownLoad.dll"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\SysLoad.dll"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\TrayDlg.bin"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\TrayDlg.dll"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\Update.lua"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\apexprogress.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\axPack.xse"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\bootthunker.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\childprocboot.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\childprocfuncloader.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\chk.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\gamepplac.dat"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\initgamer.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\loaddrv.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\packmodboot.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\parentprocboot.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\parentprocfuncloader.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\pic\apex_protect.png"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\bg.png"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\config.lua"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\errbox_icon.ico"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\errconfig.ini"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\icon.ico"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\logo.png"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\pbar.png"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\trdlg_cfg.ini"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\pic\vssver2.scc"; DestDir: "{app}\avital\pic"; Flags: ignoreversion
Source: "{#Src}\avital\showerrorinfo.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\thegameonlymod.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\trdlg.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\update.u"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\usedrv.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\vssver2.scc"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\webd.xoe"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\wolf.sys"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\avital\wolfsken.sys"; DestDir: "{app}\avital"; Flags: ignoreversion
Source: "{#Src}\bdcap32.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\cltax.xmf"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\cltgp.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\config.xfs"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\d3dx9_29.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\dbghelp.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\dogptf.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\firewall_juego.ps1"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\front_img.bmp"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\front_imgUS.bmp"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\img\Fecth.dat"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\Login.dat"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\artii\arrival"; DestDir: "{app}\img\artii"; Flags: ignoreversion
Source: "{#Src}\img\artii\paien_lab"; DestDir: "{app}\img\artii"; Flags: ignoreversion
Source: "{#Src}\img\artii\taksim"; DestDir: "{app}\img\artii"; Flags: ignoreversion
Source: "{#Src}\img\front_img.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\front_imgUS.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\game.dat"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_cancel.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_frame.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_lostpassword.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_ok.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_progressbase.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_register.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_text_id_password.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\login_versioncheck.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_cance.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_cancel.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_cancelUS.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_comingsoon.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_frame.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_frame_US.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_fulldown.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_patchdown.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_progressbase.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_start.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_startUS.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\selectgame_versioncheck.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\EventNoticeVersion.txt"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\ExitemText.dat"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\NoticeInfo.txt"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\NoticeVersion.txt"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\StringTable.dat"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\TextVersion.txt"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\WeaponText.dat"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_eventnotice1.dtx"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_eventnotice2.dtx"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_eventnotice3.dtx"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_eventnotice4.dtx"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_eventnotice5.dtx"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_notice1.png"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_notice2.png"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_notice3.png"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_notice4.png"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\sl_notice5.png"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\servernotice\upgradetext.dat"; DestDir: "{app}\img\servernotice"; Flags: ignoreversion
Source: "{#Src}\img\softnyx.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\softnyx2.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\img\sys.bmp"; DestDir: "{app}\img"; Flags: ignoreversion
Source: "{#Src}\launcher_config.ini"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_neo_bg.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_neo_play_down.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_neo_play_hover.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_neo_play_normal.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_noticias.txt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_promo.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\launcher_promo_grande.png"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\login_text_id_password.bmp"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\ltmsg.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\mss32.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\mssdolby.flt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\mssds3d.flt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\mssdsp.flt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msseax.flt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\mssogg.asi"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msssrs.flt"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msvcp100.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msvcp71.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msvcr100.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\msvcr71.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\selectgame_frame_US.bmp"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\server.dll"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\sl.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\sound.xfs"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\tienda_base.dat"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\tienda_panel.ini"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\tienda_panel.ps1"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\wolf.sys"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\wolf.xfs"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\wolfteam_install.ico"; DestDir: "{app}"; Flags: ignoreversion
Source: "{#Src}\wolfteam_latam.ico"; DestDir: "{app}"; Flags: ignoreversion

[Icons]
Name: "{autodesktop}\{#AppName}"; Filename: "{app}\WolfTeam Latam.exe"; WorkingDir: "{app}"; IconFilename: "{app}\wolfteam_latam.ico"; Comment: "Jugar WolfTeam Latam"
Name: "{group}\{#AppName}"; Filename: "{app}\WolfTeam Latam.exe"; WorkingDir: "{app}"; IconFilename: "{app}\wolfteam_latam.ico"
Name: "{group}\Como jugar"; Filename: "{app}\LEEME - COMO JUGAR.txt"; WorkingDir: "{app}"
Name: "{group}\Desinstalar {#AppName}"; Filename: "{uninstallexe}"

[Run]
Filename: "{app}\WolfTeam Latam.exe"; WorkingDir: "{app}"; Description: "Abrir {#AppName} ahora"; Flags: nowait postinstall skipifsilent

[UninstallDelete]
Type: files; Name: "{app}\*.log"
Type: files; Name: "{app}\actualizador.cache"
Type: dirifempty; Name: "{app}"

