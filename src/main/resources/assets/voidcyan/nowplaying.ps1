# VoidCyan Now Playing helper (started by the game, stops when the game closes).
# Reads what's playing from Windows' media controls (the same info as the volume flyout) and prints one JSON line
# about every 400 ms. Commands (toggle / next / prev) arrive through the command file.
param([int]$ParentPid, [string]$CommandFile, [string]$ArtDir, [int]$SpotifyOnly)

$ErrorActionPreference = 'SilentlyContinue'
Add-Type -AssemblyName System.Runtime.WindowsRuntime
Add-Type -AssemblyName System.Drawing

$asTask = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object {
   $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1'
})[0]

function Await($op, [Type]$type) {
   $task = $asTask.MakeGenericMethod($type).Invoke($null, @($op))
   $task.Wait(3000) | Out-Null
   return $task.Result
}

[Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime] | Out-Null
[Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime] | Out-Null
$mgrType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]
$propsType = [Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties]
$streamType = [Windows.Storage.Streams.IRandomAccessStreamWithContentType]
$mgr = Await ($mgrType::RequestAsync()) $mgrType

# PowerShell can't pick the overload for the WinRT stream it gets back, so call it directly
[Windows.Storage.Streams.IInputStream, Windows.Storage.Streams, ContentType = WindowsRuntime] | Out-Null
$asStream = [System.IO.WindowsRuntimeStreamExtensions].GetMethod('AsStreamForRead', [Type[]]@([Windows.Storage.Streams.IInputStream]))

$lastKey = ''
$art = ''
$artTries = 0
New-Item -ItemType Directory -Force -Path $ArtDir | Out-Null

while ($true) {
   if (-not (Get-Process -Id $ParentPid -ErrorAction SilentlyContinue)) { exit }
   $session = $mgr.GetSessions() | Where-Object { $_.SourceAppUserModelId -like '*Spotify*' } | Select-Object -First 1
   if (-not $session -and $SpotifyOnly -eq 0) { $session = $mgr.GetCurrentSession() }

   if (Test-Path $CommandFile) {
      $cmd = (Get-Content $CommandFile -Raw).Trim()
      Remove-Item $CommandFile -Force
      if ($session) {
         switch ($cmd) {
            'toggle' { Await ($session.TryTogglePlayPauseAsync()) ([bool]) | Out-Null }
            'next' { Await ($session.TrySkipNextAsync()) ([bool]) | Out-Null }
            'prev' { Await ($session.TrySkipPreviousAsync()) ([bool]) | Out-Null }
         }
      }
   }

   if ($session) {
      $props = Await ($session.TryGetMediaPropertiesAsync()) $propsType
      $tl = $session.GetTimelineProperties()
      $pb = $session.GetPlaybackInfo()
      $key = "$($props.Artist)|$($props.Title)"
      if ($key -ne $lastKey) {
         $lastKey = $key
         $art = ''
         $artTries = 0
      }
      # Cover art, saved as a small PNG the game can load. Apps often send it a moment after the song name, so keep
      # looking for a little while.
      if ($art -eq '' -and $artTries -lt 15) {
         $artTries++
         if ($props.Thumbnail) {
            try {
               $ras = Await ($props.Thumbnail.OpenReadAsync()) $streamType
               $net = $asStream.Invoke($null, @($ras))
               $img = [System.Drawing.Image]::FromStream($net)
               $bmp = New-Object System.Drawing.Bitmap 128, 128
               $g = [System.Drawing.Graphics]::FromImage($bmp)
               $g.InterpolationMode = [System.Drawing.Drawing2D.InterpolationMode]::HighQualityBicubic
               $g.DrawImage($img, 0, 0, 128, 128)
               $g.Dispose()
               Get-ChildItem $ArtDir -Filter 'cover_*.png' | Remove-Item -Force
               $art = Join-Path $ArtDir ('cover_' + [Math]::Abs($key.GetHashCode()) + '.png')
               $bmp.Save($art, [System.Drawing.Imaging.ImageFormat]::Png)
               $bmp.Dispose()
               $img.Dispose()
               $net.Dispose()
            } catch { $art = '' }
         }
      }
      $out = [ordered]@{
         app = [string]$session.SourceAppUserModelId
         title = [string]$props.Title
         artist = [string]$props.Artist
         album = [string]$props.AlbumTitle
         status = [int]$pb.PlaybackStatus
         pos = [long]$tl.Position.TotalMilliseconds
         end = [long]$tl.EndTime.TotalMilliseconds
         updated = [long]$tl.LastUpdatedTime.ToUnixTimeMilliseconds()
         art = $art
      }
      # Non-English titles: written as \uXXXX so the console's code page can't garble them
      $json = [regex]::Replace(($out | ConvertTo-Json -Compress), '[^\x00-\x7F]', { param($m) '\u{0:x4}' -f [int][char]$m.Value })
      [Console]::Out.WriteLine($json)
   } else {
      [Console]::Out.WriteLine('{}')
   }
   [Console]::Out.Flush()
   Start-Sleep -Milliseconds 400
}
