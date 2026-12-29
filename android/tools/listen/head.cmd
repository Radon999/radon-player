@echo off
title Radon Player: listening to your songs
set "RADON_SELF=%~f0"
powershell -NoProfile -ExecutionPolicy Bypass -Command "$t=[IO.File]::ReadAllText($env:RADON_SELF,[Text.Encoding]::UTF8); iex $t.Substring($t.LastIndexOf('#'+'START#'))"
if not defined RADON_LISTEN_TEST pause
exit /b
#START#
# Radon Player: listens to the songs that have a mood example, all the way through, and saves measurements of them.
# It only reads your music: it changes nothing, sends nothing, and what it saves is not sound.
$ErrorActionPreference = 'Stop'
$data = if ($env:RADON_DATA) { $env:RADON_DATA } else { Join-Path $env:APPDATA 'Radon Player' }
$out = if ($env:RADON_LISTEN_OUT) { $env:RADON_LISTEN_OUT } else { Join-Path ([Environment]::GetFolderPath('Desktop')) 'Radon Player listening' }
$limit = if ($env:RADON_LISTEN_TEST) { [int]$env:RADON_LISTEN_TEST } else { 0 }
New-Item -ItemType Directory -Force $out | Out-Null
$ff = $env:RADON_FFMPEG
if (-not $ff) {
  $places = @("$env:LOCALAPPDATA\Radon Player", "$env:ProgramFiles\Radon Player", "${env:ProgramFiles(x86)}\Radon Player", "$env:LOCALAPPDATA\Programs\Radon Player") | Where-Object { Test-Path $_ }
  try { $r = Get-Process 'Radon Player' -ErrorAction SilentlyContinue | Select-Object -First 1; if ($r.Path) { $places += (Split-Path $r.Path) } } catch { }
  foreach ($p in $places) { $x = Get-ChildItem $p -Recurse -Filter ffmpeg.exe -ErrorAction SilentlyContinue | Select-Object -First 1; if ($x) { $ff = $x.FullName; break } }
}
if (-not $ff) { $c = Get-Command ffmpeg.exe -ErrorAction SilentlyContinue; if ($c) { $ff = $c.Path } }
if (-not $ff) { Write-Host 'Radon Player was not found on this PC. Open Radon Player, then run this again.'; return }
[IO.File]::WriteAllText((Join-Path $out 'list.txt'), $LIST)
Add-Type -TypeDefinition $CODE -ReferencedAssemblies System, System.Core, System.IO.Compression
Write-Host 'Radon Player is going to listen to your songs. It only reads them.'
Write-Host 'If you close this window, run it again later: it goes on where it stopped.'
$code = [RadonListen]::Run($ff, $data, $out, $limit)
if ($code -eq 0 -and -not $env:RADON_LISTEN_TEST) { Write-Host ''; Write-Host 'Send Claude every radon-listen file in the folder that just opened.'; Start-Process explorer.exe $out }
