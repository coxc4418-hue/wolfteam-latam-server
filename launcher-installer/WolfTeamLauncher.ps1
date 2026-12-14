<# =============================================================================
   WOLFTEAM PRIVATE-SERVER LAUNCHER (2009-2010 Clásico)
   -----------------------------------------------------------------------------
   Runs on any modern Windows machine without external dependencies.
   Configurable via launcher_config.ini.
   ============================================================================= #>

# ============================ CONFIG =========================================
$ConfigFile = Join-Path $PSScriptRoot "launcher_config.ini"
$ServerIP   = "127.0.0.1"
$WebPort    = "80"
$LoginPath  = "/api/login.php"
$BrokerPort = "40706"

if (Test-Path $ConfigFile) {
    Get-Content $ConfigFile | ForEach-Object {
        $line = $_.Trim()
        if ($line -match "^ServerIP\s*=\s*(.+)$")   { $ServerIP   = $matches[1].Trim() }
        if ($line -match "^WebPort\s*=\s*(.+)$")    { $WebPort    = $matches[1].Trim() }
        if ($line -match "^LoginPath\s*=\s*(.+)$")  { $LoginPath  = $matches[1].Trim() }
        if ($line -match "^BrokerPort\s*=\s*(.+)$") { $BrokerPort = $matches[1].Trim() }
    }
}

$PortSuffix = if ($WebPort -eq "80") { "" } else { ":$WebPort" }
$LoginUrl   = "http://${ServerIP}${PortSuffix}${LoginPath}"
$RegisterUrl = "http://${ServerIP}${PortSuffix}/api/register.php"   # v1.6.34: crear cuenta desde el launcher
$GameExe    = Join-Path $PSScriptRoot "Wolfteam.bin"
$BgImage    = Join-Path $PSScriptRoot "selectgame_frame_US.bmp"

$Num1       = "1"
$Num2       = "0"
$GameArgs   = @("{user}", "{token}", $Num1, $Num2)

# Play button coordinates in background image
$PlayX = 583; $PlayY = 582; $PlayW = 178; $PlayH = 62

# News panel: title + text + promo image. Loaded from the VPS web server
# (http://<ServerIP>/launcher/noticias.txt and promo.png) so they can be changed without
# touching the clients; falls back to the local copies in this folder.
$NewsBase  = "http://${ServerIP}${PortSuffix}/launcher/"
$NewsTitle = "BIENVENIDO A WOLFTEAM LATAM"
$NewsBody  = @"
Servidor en fase BETA. Gracias por jugar!
Sin cuenta? Pulsa CREAR CUENTA.

SOPORTE POR WHATSAPP
ADM Andreeu:  +51 916 847 411
GM Anderson:  +51 920 663 901
"@
# =============================================================================

Add-Type -AssemblyName System.Windows.Forms
Add-Type -AssemblyName System.Drawing
[System.Windows.Forms.Application]::EnableVisualStyles()

if (-not (Test-Path $BgImage)) {
    [System.Windows.Forms.MessageBox]::Show("Imagen de fondo no encontrada:`n$BgImage","WolfTeam Launcher")
    return
}
$bg = [System.Drawing.Bitmap]::FromFile($BgImage)

function Get-WebBytes($url){
    try {
        $req = [System.Net.HttpWebRequest]::Create($url)
        $req.Timeout = 2500; $req.ReadWriteTimeout = 2500
        $req.UserAgent = "WolfLoader/1.0"
        $res = $req.GetResponse()
        $ms = New-Object System.IO.MemoryStream
        $res.GetResponseStream().CopyTo($ms); $res.Close()
        return ,$ms.ToArray()
    } catch { return $null }
}

# noticias.txt: first line = title, the rest = text (UTF-8)
$newsBytes = Get-WebBytes ($NewsBase + "noticias.txt")
$script:webUp = [bool]$newsBytes   # do not wait twice when the VPS is down
$newsLocal = Join-Path $PSScriptRoot "launcher_noticias.txt"
if (-not $newsBytes -and (Test-Path $newsLocal)) { $newsBytes = [System.IO.File]::ReadAllBytes($newsLocal) }
if ($newsBytes) {
    $txt = [System.Text.Encoding]::UTF8.GetString($newsBytes).TrimStart([char]0xFEFF) -replace "`r",""
    $lines = $txt -split "`n"
    if ($lines.Count -ge 1 -and $lines[0].Trim()) {
        $NewsTitle = $lines[0].Trim()
        $NewsBody  = (($lines | Select-Object -Skip 1) -join "`r`n").Trim("`r","`n")
    }
}

# promo.png (270x338) shown on the right; click opens promo_grande.png
$promoImg = $null
$promoBytes = if ($script:webUp) { Get-WebBytes ($NewsBase + "promo.png") } else { $null }
$promoLocal = Join-Path $PSScriptRoot "launcher_promo.png"
if (-not $promoBytes -and (Test-Path $promoLocal)) { $promoBytes = [System.IO.File]::ReadAllBytes($promoLocal) }
if ($promoBytes) {
    try { $promoImg = [System.Drawing.Image]::FromStream((New-Object System.IO.MemoryStream(,$promoBytes))) } catch { $promoImg = $null }
}

# v1.6.30: diseño NEO (futurista); fondo y boton generados por lt\build_launcher_neo.py. Si faltan los
# archivos, se usa el diseño clasico (selectgame_frame_US.bmp).
$NeoBg = Join-Path $PSScriptRoot "launcher_neo_bg.png"
$Neo = (Test-Path $NeoBg) -and (Test-Path (Join-Path $PSScriptRoot "launcher_neo_play_normal.png"))
if ($Neo) { $bg = [System.Drawing.Bitmap]::FromFile($NeoBg) }

$form = New-Object System.Windows.Forms.Form
$form.Text = "WolfTeam 2009-2010"
$form.FormBorderStyle = 'None'
$form.StartPosition = 'CenterScreen'
$form.ClientSize = New-Object System.Drawing.Size($bg.Width, $bg.Height)
$form.BackgroundImage = $bg
$form.BackgroundImageLayout = 'None'
$form.KeyPreview = $true

$script:drag=$false; $script:dx=0; $script:dy=0
$form.Add_MouseDown({ $script:drag=$true; $script:dx=$_.X; $script:dy=$_.Y })
$form.Add_MouseUp(  { $script:drag=$false })
$form.Add_MouseMove({ if($script:drag){ $form.Left += ($_.X - $script:dx); $form.Top += ($_.Y - $script:dy) } })
$form.Add_KeyDown({ if($_.KeyCode -eq 'Escape'){ $form.Close() } })

$BLACK = [System.Drawing.Color]::Black
$WHITE = [System.Drawing.Color]::White
$RED   = [System.Drawing.Color]::FromArgb(220,40,40)
$GRAY  = [System.Drawing.Color]::FromArgb(160,165,170)
$FIELD = [System.Drawing.Color]::FromArgb(18,20,24)
$CYAN  = [System.Drawing.Color]::FromArgb(0,229,255)
$VIOLET= [System.Drawing.Color]::FromArgb(190,120,255)
$GREEN = [System.Drawing.Color]::FromArgb(60,255,170)
$DIM   = [System.Drawing.Color]::FromArgb(40,90,120)
if ($Neo) { $RED = [System.Drawing.Color]::FromArgb(255,70,90); $GRAY = [System.Drawing.Color]::FromArgb(150,175,195) }
$FontName = if ((New-Object System.Drawing.Font("Bahnschrift",10)).Name -eq "Bahnschrift") { "Bahnschrift" } else { "Segoe UI" }
try { $form.GetType().GetProperty('DoubleBuffered', [Reflection.BindingFlags]'NonPublic,Instance').SetValue($form, $true, $null) } catch { }

function New-Label($text,$x,$y,$w,$h,$size,$bold,$color){
    $l = New-Object System.Windows.Forms.Label
    $l.Text = $text
    $l.Location = New-Object System.Drawing.Point($x,$y)
    $l.Size = New-Object System.Drawing.Size($w,$h)
    $style = if($bold){[System.Drawing.FontStyle]::Bold}else{[System.Drawing.FontStyle]::Regular}
    $l.Font = New-Object System.Drawing.Font($(if($Neo){$FontName}else{"Arial"}),$size,$style)
    $l.ForeColor = $color
    $l.BackColor = if ($Neo) { [System.Drawing.Color]::Transparent } else { $BLACK }
    $form.Controls.Add($l)
    return $l
}

function New-Field($x,$y,$w,$pass){
    $t = New-Object System.Windows.Forms.TextBox
    $t.Location = New-Object System.Drawing.Point($x,$y)
    $t.Size = New-Object System.Drawing.Size($w,26)
    $t.ForeColor = $WHITE
    if ($Neo) {
        $t.BackColor = [System.Drawing.Color]::FromArgb(9,15,30)
        $t.BorderStyle = 'None'
        $t.Font = New-Object System.Drawing.Font($FontName,13)
        $line = New-Object System.Windows.Forms.Panel           # subrayado de neon (se enciende al escribir)
        $line.Location = New-Object System.Drawing.Point($x,($y+26)); $line.Size = New-Object System.Drawing.Size($w,2)
        $line.BackColor = $DIM
        $form.Controls.Add($line)
        $t.Tag = $line
        $t.Add_GotFocus({ $this.Tag.BackColor = $CYAN })
        $t.Add_LostFocus({ $this.Tag.BackColor = $DIM })
    } else {
        $t.BackColor = $FIELD; $t.BorderStyle = 'FixedSingle'; $t.Font = New-Object System.Drawing.Font("Arial",11)
    }
    if ($pass) { $t.UseSystemPasswordChar = $true }
    $form.Controls.Add($t)
    return $t
}

$promo = $null
if ($promoImg) {
    $promo = New-Object System.Windows.Forms.PictureBox
    $promo.Image = $promoImg
    $promo.SizeMode = 'Zoom'
    $promo.Cursor = 'Hand'
    $promo.Add_Click({
        $big = Join-Path $PSScriptRoot "launcher_promo_grande.png"
        $bigBytes = Get-WebBytes ($NewsBase + "promo_grande.png")
        if ($bigBytes) {
            $big = Join-Path $env:TEMP "wolfteam_promo_grande.png"
            [System.IO.File]::WriteAllBytes($big, $bigBytes)
        }
        if (Test-Path $big) { Start-Process $big }
    })
}

if ($Neo) {
    # ---- diseño NEO: paneles de vidrio, neon cian/violeta, lobos del juego (launcher_neo_*.png)
    $btnMin = New-Label "—" 884 4 34 26 12 $true $GRAY
    $btnMin.TextAlign = 'MiddleCenter'; $btnMin.Cursor = 'Hand'
    $btnMin.Add_MouseEnter({ $btnMin.ForeColor = $CYAN }); $btnMin.Add_MouseLeave({ $btnMin.ForeColor = $GRAY })
    $btnMin.Add_Click({ $form.WindowState = 'Minimized' })
    $btnX = New-Label "X" 920 4 34 26 12 $true $GRAY
    $btnX.TextAlign = 'MiddleCenter'; $btnX.Cursor = 'Hand'
    $btnX.Add_MouseEnter({ $btnX.ForeColor = $RED }); $btnX.Add_MouseLeave({ $btnX.ForeColor = $GRAY })
    $btnX.Add_Click({ $form.Close() })

    (New-Label $NewsTitle 660 98 262 40 11 $true $VIOLET) | Out-Null
    $bodyH = if ($promo) { 142 } else { 262 }
    (New-Label $NewsBody 660 138 255 $bodyH 9.5 $false ([System.Drawing.Color]::FromArgb(215,225,240))) | Out-Null
    if ($promo) {
        $promo.Location = New-Object System.Drawing.Point(660,284)
        $promo.Size = New-Object System.Drawing.Size(255,112)
        $promo.BackColor = [System.Drawing.Color]::FromArgb(8,10,24)
        $form.Controls.Add($promo)
    }

    (New-Label "USUARIO" 60 350 200 22 9 $true $CYAN) | Out-Null
    $tbUser = New-Field 60 374 276 $false
    $lblPass = New-Label ("CONTRASE" + [char]0x00D1 + "A") 60 404 200 28 9 $true $CYAN
    $lblPass.TextAlign = 'BottomLeft'; $lblPass.UseCompatibleTextRendering = $true
    $tbPass = New-Field 60 436 276 $true
    $status = New-Label "Listo para conectar con el servidor." 60 474 284 38 9 $false $GRAY
    $regLink = New-Label ([char]0x00BF + "No tienes cuenta?  CREAR CUENTA") 60 516 284 24 10 $true $VIOLET

    $imgN = [System.Drawing.Image]::FromFile((Join-Path $PSScriptRoot "launcher_neo_play_normal.png"))
    $imgH = [System.Drawing.Image]::FromFile((Join-Path $PSScriptRoot "launcher_neo_play_hover.png"))
    $imgD = [System.Drawing.Image]::FromFile((Join-Path $PSScriptRoot "launcher_neo_play_down.png"))
    $play = New-Object System.Windows.Forms.PictureBox
    $play.Image = $imgN
    $play.Location = New-Object System.Drawing.Point(636,470)
    $play.Size = New-Object System.Drawing.Size(294,86)
    $play.Cursor = 'Hand'
    $play.Add_MouseEnter({ $play.Image = $imgH }); $play.Add_MouseLeave({ $play.Image = $imgN })
    $play.Add_MouseDown({ $play.Image = $imgD }); $play.Add_MouseUp({ $play.Image = $imgH })
    $form.Controls.Add($play)

    # v1.6.34: botones de la comunidad bajo las noticias. Enlaces en <servidor>/launcher/enlaces.txt
    # (una linea "WHATSAPP|url" y "DISCORD|url"), asi se cambian sin reinstalar; si falta, valen estos.
    $script:links = @{ WHATSAPP = "https://chat.whatsapp.com/EZHpQt8nvk239OpiuhEUAa"; DISCORD = "https://discord.com/invite/xGmxtDwSQ2" }
    $linkBytes = if ($script:webUp) { Get-WebBytes ($NewsBase + "enlaces.txt") } else { $null }
    if ($linkBytes) {
        foreach ($ln in ([System.Text.Encoding]::UTF8.GetString($linkBytes) -split "`n")) {
            $kv = $ln.Trim() -split '\|', 2
            if ($kv.Count -eq 2 -and $kv[1] -match '^https://') { $script:links[$kv[0].Trim().ToUpper()] = $kv[1].Trim() }
        }
    }
    function New-LinkButton($text, $key, $x, $back) {
        $b = New-Label $text $x 418 124 30 10 $true $WHITE
        $b.TextAlign = 'MiddleCenter'; $b.Cursor = 'Hand'; $b.BackColor = $back; $b.Tag = @($back, $key)
        $b.Add_MouseEnter({ $c = $this.Tag[0]; $this.BackColor = [System.Drawing.Color]::FromArgb([Math]::Min(255, $c.R + 40), [Math]::Min(255, $c.G + 40), [Math]::Min(255, $c.B + 40)) })
        $b.Add_MouseLeave({ $this.BackColor = $this.Tag[0] })
        $b.Add_Click({ try { Start-Process $script:links[$this.Tag[1]] } catch { } })
        return $b
    }
    (New-LinkButton "WHATSAPP" "WHATSAPP" 660 ([System.Drawing.Color]::FromArgb(18, 140, 76))) | Out-Null
    (New-LinkButton "DISCORD" "DISCORD" 791 ([System.Drawing.Color]::FromArgb(88, 101, 242))) | Out-Null

    # estado del servidor: se mide una vez al abrir; el punto late
    $srv = New-Label "o  COMPROBANDO SERVIDOR..." 640 566 300 20 9 $true $GRAY
    (New-Label "v1.6.35  ·  NEO" 40 566 200 20 9 $false ([System.Drawing.Color]::FromArgb(90,120,150))) | Out-Null
    $script:pt = 0; $script:srvColor = $GRAY
    $pulse = New-Object System.Windows.Forms.Timer
    $pulse.Interval = 120
    $pulse.Add_Tick({
        $script:pt++
        if ($script:pt -eq 3) {
            $ok = $false
            try {
                $sw = [Diagnostics.Stopwatch]::StartNew()
                $tc = New-Object System.Net.Sockets.TcpClient
                $ar = $tc.BeginConnect($ServerIP, [int]$BrokerPort, $null, $null)
                $ok = $ar.AsyncWaitHandle.WaitOne(1500) -and $tc.Connected
                $ms = $sw.ElapsedMilliseconds; $tc.Close()
            } catch { $ok = $false }
            if ($ok) { $srv.Text = [char]0x25CF + "  SERVIDOR EN LINEA  ·  $ms ms"; $script:srvColor = $GREEN }
            else     { $srv.Text = [char]0x25CF + "  SERVIDOR SIN RESPUESTA"; $script:srvColor = $RED }
        }
        if ($script:pt -gt 3) {
            $k = 0.55 + 0.45 * [Math]::Abs([Math]::Sin($script:pt / 5.0))
            $c = $script:srvColor
            $srv.ForeColor = [System.Drawing.Color]::FromArgb([int]($c.R*$k), [int]($c.G*$k), [int]($c.B*$k))
        }
    })
    $pulse.Start()
} else {
    $newsW = if ($promo) { 365 } else { 620 }
    (New-Label $NewsTitle 95 135 ($newsW + 20) 30 15 $true $RED) | Out-Null
    (New-Label $NewsBody  95 175 $newsW 240 10 $false $WHITE) | Out-Null
    if ($promo) {
        $promo.Location = New-Object System.Drawing.Point(475,122)
        $promo.Size = New-Object System.Drawing.Size(270,338)
        $promo.BackColor = $BLACK
        $form.Controls.Add($promo)
    }
    (New-Label "USUARIO" 95 430 200 20 10 $true $GRAY) | Out-Null
    $tbUser = New-Field 95 453 240 $false
    (New-Label ("CONTRASE" + [char]0x00D1 + "A") 95 490 200 20 10 $true $GRAY) | Out-Null
    $tbPass = New-Field 95 513 240 $true
    $status = New-Label "Listo para conectar con el servidor." 95 560 480 22 9 $false $GRAY
    $regLink = New-Label "CREAR CUENTA" 345 515 130 22 10 $true $RED
    $rect = New-Object System.Drawing.Rectangle($PlayX,$PlayY,$PlayW,$PlayH)
    $crop = $bg.Clone($rect, $bg.PixelFormat)
    $play = New-Object System.Windows.Forms.PictureBox
    $play.Image = $crop
    $play.Location = New-Object System.Drawing.Point($PlayX,$PlayY)
    $play.Size = New-Object System.Drawing.Size($PlayW,$PlayH)
    $play.SizeMode = 'Normal'
    $play.Cursor = 'Hand'
    $form.Controls.Add($play)
}

# ============================ CREAR CUENTA (v1.6.34) ============================
# Cuadro de registro: usuario, apodo y contrasena -> api/register.php (mismas reglas y kit inicial que
# el panel). Al terminar deja el usuario y la contrasena puestos en el launcher para pulsar JUGAR.
function Show-RegisterDialog {
    $dlg = New-Object System.Windows.Forms.Form
    $dlg.FormBorderStyle = 'None'; $dlg.StartPosition = 'CenterParent'; $dlg.ShowInTaskbar = $false
    $dlg.ClientSize = New-Object System.Drawing.Size(440, 470)
    $dlg.BackColor = [System.Drawing.Color]::FromArgb(7, 11, 24)
    $dlg.KeyPreview = $true
    $dlg.Text = "Crear cuenta - WolfTeam Latam"
    try { $dlg.GetType().GetProperty('DoubleBuffered', [Reflection.BindingFlags]'NonPublic,Instance').SetValue($dlg, $true, $null) } catch { }
    $dlg.Add_Paint({
        $g = $_.Graphics
        $pen = New-Object System.Drawing.Pen($CYAN, 2)
        $g.DrawRectangle($pen, 1, 1, $this.ClientSize.Width - 3, $this.ClientSize.Height - 3)
        $pen2 = New-Object System.Drawing.Pen($VIOLET, 3)
        $g.DrawLine($pen2, 24, 64, 110, 64)
        $pen.Dispose(); $pen2.Dispose()
    })
    $script:rdrag = $false
    $dlg.Add_MouseDown({ $script:rdrag = $true; $script:rdx = $_.X; $script:rdy = $_.Y })
    $dlg.Add_MouseUp({ $script:rdrag = $false })
    $dlg.Add_MouseMove({ if ($script:rdrag) { $dlg.Left += ($_.X - $script:rdx); $dlg.Top += ($_.Y - $script:rdy) } })
    $fn = $(if ($Neo) { $FontName } else { "Arial" })

    function Add-L($text, $x, $y, $w, $h, $size, $bold, $color) {
        $l = New-Object System.Windows.Forms.Label
        $l.Text = $text; $l.Location = New-Object System.Drawing.Point($x, $y); $l.Size = New-Object System.Drawing.Size($w, $h)
        $l.Font = New-Object System.Drawing.Font($fn, $size, $(if ($bold) { [System.Drawing.FontStyle]::Bold } else { [System.Drawing.FontStyle]::Regular }))
        $l.ForeColor = $color; $l.BackColor = [System.Drawing.Color]::Transparent
        $dlg.Controls.Add($l); return $l
    }
    function Add-F($y, $pass, $max) {
        $t = New-Object System.Windows.Forms.TextBox
        $t.Location = New-Object System.Drawing.Point(24, $y); $t.Size = New-Object System.Drawing.Size(392, 26)
        $t.BackColor = [System.Drawing.Color]::FromArgb(14, 22, 42); $t.ForeColor = $WHITE
        $t.BorderStyle = 'None'; $t.Font = New-Object System.Drawing.Font($fn, 13); $t.MaxLength = $max
        if ($pass) { $t.UseSystemPasswordChar = $true }
        $line = New-Object System.Windows.Forms.Panel
        $line.Location = New-Object System.Drawing.Point(24, ($y + 26)); $line.Size = New-Object System.Drawing.Size(392, 2); $line.BackColor = $DIM
        $dlg.Controls.Add($line); $t.Tag = $line
        $t.Add_GotFocus({ $this.Tag.BackColor = $CYAN }); $t.Add_LostFocus({ $this.Tag.BackColor = $DIM })
        $dlg.Controls.Add($t); return $t
    }
    function Add-B($text, $x, $w, $fore, $back) {
        $b = New-Object System.Windows.Forms.Label
        $b.Text = $text; $b.TextAlign = 'MiddleCenter'; $b.Cursor = 'Hand'
        $b.Location = New-Object System.Drawing.Point($x, 396); $b.Size = New-Object System.Drawing.Size($w, 46)
        $b.Font = New-Object System.Drawing.Font($fn, 12, [System.Drawing.FontStyle]::Bold)
        $b.ForeColor = $fore; $b.BackColor = $back; $b.Tag = $back
        $b.Add_MouseEnter({ $c = $this.Tag; $this.BackColor = [System.Drawing.Color]::FromArgb([Math]::Min(255, $c.R + 35), [Math]::Min(255, $c.G + 35), [Math]::Min(255, $c.B + 35)) })
        $b.Add_MouseLeave({ $this.BackColor = $this.Tag })
        $dlg.Controls.Add($b); return $b
    }

    (Add-L "CREAR CUENTA" 22 22 300 36 18 $true $CYAN) | Out-Null
    $x = Add-L "X" 400 8 32 28 12 $true $GRAY
    $x.TextAlign = 'MiddleCenter'; $x.Cursor = 'Hand'
    $x.Add_MouseEnter({ $this.ForeColor = $RED }); $x.Add_MouseLeave({ $this.ForeColor = $GRAY })
    $x.Add_Click({ $dlg.Close() })

    (Add-L "USUARIO  (para entrar: 3 a 16 letras, numeros o _)" 24 82 400 20 9 $true $CYAN) | Out-Null
    $fUser = Add-F 104 $false 16
    (Add-L "APODO  (tu nombre en el juego: 2 a 12 letras, numeros o _)" 24 144 400 20 9 $true $CYAN) | Out-Null
    $fNick = Add-F 166 $false 12
    $lp1 = Add-L ("CONTRASE" + [char]0x00D1 + "A  (4 a 32 caracteres, sin espacios)") 24 200 400 26 9 $true $CYAN
    $fPass = Add-F 228 $true 32
    $lp2 = Add-L ("REPETIR CONTRASE" + [char]0x00D1 + "A") 24 262 400 26 9 $true $CYAN
    foreach ($l in @($lp1, $lp2)) { $l.TextAlign = 'BottomLeft'; $l.UseCompatibleTextRendering = $true }   # la tilde de la Ñ se cortaba
    $fPass2 = Add-F 290 $true 32
    $msg = Add-L "Completa los datos y pulsa CREAR CUENTA." 24 332 392 48 9.5 $false $GRAY

    $bOk = Add-B "CREAR CUENTA" 24 240 ([System.Drawing.Color]::FromArgb(5, 10, 20)) $CYAN
    $bNo = Add-B "CANCELAR" 276 140 $GRAY ([System.Drawing.Color]::FromArgb(22, 30, 52))
    $bNo.Add_Click({ $dlg.Close() })

    $script:regBusy = $false
    $doReg = {
        if ($script:regBusy) { return }
        $u = $fUser.Text.Trim(); $n = $fNick.Text.Trim(); $p = $fPass.Text; $p2 = $fPass2.Text
        $err = $null
        if ($u -notmatch '^[A-Za-z0-9_]{3,16}$') { $err = "El usuario debe tener de 3 a 16 letras, numeros o _ (sin espacios)."; $fUser.Focus() | Out-Null }
        elseif ($n -notmatch '^[A-Za-z0-9_]{2,12}$') { $err = "El apodo debe tener de 2 a 12 letras, numeros o _ (sin espacios, tildes ni simbolos)."; $fNick.Focus() | Out-Null }
        elseif ($p -cnotmatch '^[\x21-\x7E]{4,32}$') { $err = "La contrase" + [char]0x00F1 + "a debe tener de 4 a 32 caracteres, sin espacios ni tildes."; $fPass.Focus() | Out-Null }
        elseif ($p -cne $p2) { $err = "Las contrase" + [char]0x00F1 + "as no coinciden."; $fPass2.Focus() | Out-Null }
        if ($err) { $msg.Text = $err; $msg.ForeColor = $RED; return }
        $script:regBusy = $true
        $msg.Text = "Creando la cuenta..."; $msg.ForeColor = $CYAN
        [System.Windows.Forms.Application]::DoEvents()
        try {
            $body = "user=$([uri]::EscapeDataString($u))&pass=$([uri]::EscapeDataString($p))&callsign=$([uri]::EscapeDataString($n))"
            $r = Invoke-RestMethod -Uri $RegisterUrl -Method Post -Body $body -ContentType "application/x-www-form-urlencoded" `
                   -TimeoutSec 10 -Headers @{ "User-Agent" = "WolfLoader/1.0" }
        } catch {
            $msg.Text = "No se pudo conectar con el servidor. Revisa tu internet e intenta de nuevo."; $msg.ForeColor = $RED
            $script:regBusy = $false; return
        }
        if (-not $r.ok) {
            $msg.Text = $(if ($r.error) { "$($r.error)" } else { "No se pudo crear la cuenta." }); $msg.ForeColor = $RED
            $script:regBusy = $false; return
        }
        [System.Windows.Forms.MessageBox]::Show($dlg,
            "Cuenta creada.`n`nUsuario: $u`nApodo en el juego: $n`n`nYa puedes pulsar JUGAR.", "WolfTeam Latam", 'OK', 'Information') | Out-Null
        $tbUser.Text = $u; $tbPass.Text = $p
        $status.Text = "Cuenta creada. Pulsa JUGAR para entrar."; $status.ForeColor = $GREEN
        $script:regBusy = $false
        $dlg.Close()
    }
    $bOk.Add_Click($doReg)
    $fUser.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { $fNick.Focus() } })
    $fNick.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { $fPass.Focus() } })
    $fPass.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { $fPass2.Focus() } })
    $fPass2.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { & $doReg } })
    $dlg.Add_KeyDown({ if ($_.KeyCode -eq 'Escape') { $dlg.Close() } })
    $dlg.Add_Shown({ $fUser.Focus() | Out-Null })
    [void]$dlg.ShowDialog($form)
    $dlg.Dispose()
}

$regLink.Cursor = 'Hand'
$regLink.Tag = $regLink.ForeColor
$regLink.Add_MouseEnter({ $this.ForeColor = $CYAN })
$regLink.Add_MouseLeave({ $this.ForeColor = $this.Tag })
$regLink.Add_Click({ Show-RegisterDialog })

$script:launching = $false
$DoLogin = {
    # Never start the game twice: two instances with the same account kick each other
    # right after the world list (no channels shown).
    if ($script:launching -or $script:updating) { return }
    if (Get-Process -ErrorAction SilentlyContinue | Where-Object { $_.ProcessName -like "Wolfteam*" }) {
        $status.Text = "WolfTeam ya esta abierto. Cierralo (o reinicia la PC) e intenta de nuevo."; $status.ForeColor = $RED; return
    }
    $script:launching = $true
    $u = $tbUser.Text.Trim(); $p = $tbPass.Text
    if (-not $u -or -not $p) { $status.Text = ("Ingresa usuario y contrase" + [char]0x00F1 + "a."); $status.ForeColor = $RED; $script:launching = $false; return }
    $status.Text = "Conectando con el servidor..."; $status.ForeColor = $(if($Neo){$CYAN}else{$WHITE})
    [System.Windows.Forms.Application]::DoEvents()
    try {
        $body = "user=$([uri]::EscapeDataString($u))&pass=$([uri]::EscapeDataString($p))"
        $resp = Invoke-RestMethod -Uri $LoginUrl -Method Post -Body $body `
                  -ContentType "application/x-www-form-urlencoded" -TimeoutSec 8 `
                  -Headers @{ "User-Agent" = "WolfLoader/1.0" }
    } catch {
        $status.Text = "Fallo de conexion: $($_.Exception.Message)"; $status.ForeColor = $RED; $script:launching = $false; return
    }
    if (-not $resp.ok) {
        $msg = if ($resp.error) { $resp.error } else { "Credenciales invalidas." }
        $status.Text = $msg; $status.ForeColor = $RED; $script:launching = $false; return
    }
    $ip = "$($resp.ip)"; $port = "$($resp.port)"; $token = "$($resp.token)"
    if ($ip -eq "127.0.0.1" -and $ServerIP -ne "127.0.0.1") {
        $ip = $ServerIP
    }
    if ([string]::IsNullOrWhiteSpace($token) -or ($token -notmatch '^[0-9A-Fa-f]+$')) {
        $token = "DEADBEEFDEADBEEFDEADBEEFDEADBEEF"
    }
    $status.Text = "Sesion correcta. Iniciando WolfTeam..."; $status.ForeColor = [System.Drawing.Color]::FromArgb(60,255,170)
    [System.Windows.Forms.Application]::DoEvents()

    if (-not (Test-Path $GameExe)) { $status.Text = "Binario de juego no encontrado: $GameExe"; $status.ForeColor = $RED; return }
    $argList = @()
    foreach ($a in $GameArgs) {
        $argList += ($a -replace '\{user\}',$u -replace '\{ip\}',$ip -replace '\{port\}',$port -replace '\{token\}',$token)
    }
    try {
        $exeFull = (Resolve-Path $GameExe).Path
        $wd = Split-Path -Parent $exeFull
        # IP_KSG.dat (shop cache) is KEPT: the server announces the cached version, so the game
        # loads the shop from it instead of requesting the table on every login.
        # Shop controlled from the admin panel: apply its list (on sale / hidden) to the client
        # shop before the game starts (tienda_panel.ps1; does nothing if anything is missing).
        $shopScript = Join-Path $PSScriptRoot "tienda_panel.ps1"
        if (Test-Path $shopScript) {
            $status.Text = "Actualizando la tienda..."; [System.Windows.Forms.Application]::DoEvents()
            . $shopScript
            $shopResult = Update-PanelShop $PSScriptRoot ($NewsBase + "tienda.php")
            try { Set-Content -Path (Join-Path $PSScriptRoot "tienda_panel.log") -Value ((Get-Date).ToString("s") + " " + $shopResult) -Encoding UTF8 } catch { }
        }
        # v1.6.50: asegurar carpeta Profiles/ScreenShot y archivos base (evita CProfileMgr::Init error en instalaciones limpias)
        try {
            $profDir = Join-Path $wd "Profiles"
            if (-not (Test-Path $profDir)) { New-Item -ItemType Directory -Force -Path $profDir | Out-Null }
            $ssDir = Join-Path $wd "ScreenShot"
            if (-not (Test-Path $ssDir)) { New-Item -ItemType Directory -Force -Path $ssDir | Out-Null }
            foreach ($pf in @("Default.prf", "Player.txt")) {
                $pfPath = Join-Path $profDir $pf
                if (-not (Test-Path $pfPath)) {
                    $pfBytes = Get-WebBytes ($NewsBase + $pf)
                    if ($pfBytes -and $pfBytes.Length -gt 0) { [System.IO.File]::WriteAllBytes($pfPath, $pfBytes) }
                }
            }
        } catch { }
        # v1.6.29: mouse wheel = weapon change (QuickWeapon1/2 like Profiles\Default.prf); some profiles
        # had them empty, so the wheel did nothing in game.
        try {
            $prf = Join-Path $wd "Profiles\Player.txt"
            if (Test-Path $prf) {
                $raw = [IO.File]::ReadAllText($prf, [Text.Encoding]::Default)
                $new = $raw.Replace('QuickWeapon1 = " @ @ "', 'QuickWeapon1 = " @#U@ "').Replace('QuickWeapon2 = " @ @ "', 'QuickWeapon2 = " @#D@ "')
                if ($new -ne $raw) { [IO.File]::WriteAllText($prf, $new, [Text.Encoding]::Default) }
            }
        } catch { }
        # v1.6.29: inbound firewall rule for the game, needed to HOST a room (see firewall_juego.ps1).
        $fwScript = Join-Path $PSScriptRoot "firewall_juego.ps1"
        if (Test-Path $fwScript) {
            . $fwScript
            $status.Text = "Revisando el firewall..."; [System.Windows.Forms.Application]::DoEvents()
            $fw = Get-GameFirewallState $exeFull
            if ($fw -eq 'missing' -or $fw -eq 'blocked') {
                [System.Windows.Forms.MessageBox]::Show(
                    "Para que tus amigos puedan entrar a las salas que tu crees, WolfTeam necesita un permiso en el Firewall de Windows.`n`nA continuacion Windows te pedira confirmar (solo esta vez). Pulsa 'Si'.",
                    "WolfTeam Latam - Conexion", 'OK', 'Information') | Out-Null
                $fwRes = Repair-GameFirewall $exeFull
                if ($fwRes -ne 'ok') {
                    [System.Windows.Forms.MessageBox]::Show(
                        "No se pudo agregar el permiso del Firewall ($fwRes).`nPuedes jugar, pero si creas una sala los demas podrian caerse con C114. Vuelve a abrir el launcher y acepta el permiso.",
                        "WolfTeam Latam - Conexion", 'OK', 'Warning') | Out-Null
                }
            }
        }
        $psi = New-Object System.Diagnostics.ProcessStartInfo
        $psi.FileName = $exeFull
        $psi.Arguments = ($argList -join ' ')
        $psi.WorkingDirectory = $wd
        $psi.UseShellExecute = $false
        [System.Diagnostics.Process]::Start($psi) | Out-Null
        Start-Sleep -Milliseconds 400
        $form.Close()
    } catch {
        $status.Text = "Error al iniciar: $($_.Exception.Message)"; $status.ForeColor = $RED
    }
}

# v1.6.44: automatic update - only the parts of the game that changed are downloaded (actualizador.ps1)
$script:updating = $false
$form.Add_Shown({
    $upd = Join-Path $PSScriptRoot "actualizador.ps1"
    if (-not (Test-Path $upd)) { return }
    if (Get-Process -ErrorAction SilentlyContinue | Where-Object { $_.ProcessName -like "Wolfteam*" }) { return }
    $script:updating = $true
    $play.Enabled = $false
    try {
        . $upd
        $rep = { param($t, $pct)
            $status.Text = $(if ($pct -ge 0 -and $pct -lt 100) { "$t  ($pct%)" } else { $t })
            $status.ForeColor = $(if ($Neo) { $CYAN } else { $WHITE })
            [System.Windows.Forms.Application]::DoEvents() }
        $r = Update-GameClient $PSScriptRoot ($NewsBase + "update/") $rep
        if ($r.selfUpdated) {
            # the launcher itself changed: open the new one
            $status.Text = "Launcher actualizado. Reiniciando..."; [System.Windows.Forms.Application]::DoEvents()
            $exe = Join-Path $PSScriptRoot "WolfTeam Latam.exe"
            if (Test-Path $exe) { Start-Process -FilePath $exe -WorkingDirectory $PSScriptRoot }
            else { Start-Process -FilePath (Join-Path $PSScriptRoot "WolfTeamLauncher.bat") -WorkingDirectory $PSScriptRoot }
            $form.Close(); return
        }
        if (-not $r.error) { $status.ForeColor = [System.Drawing.Color]::FromArgb(60,255,170) }
    } catch {
        $status.Text = "Listo para conectar con el servidor."
    } finally {
        $script:updating = $false
        $play.Enabled = $true
    }
})
$play.Add_Click($DoLogin)
$tbPass.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { & $DoLogin } })
$tbUser.Add_KeyDown({ if ($_.KeyCode -eq 'Enter') { $tbPass.Focus() } })

$tbUser.Select()
[void]$form.ShowDialog()
