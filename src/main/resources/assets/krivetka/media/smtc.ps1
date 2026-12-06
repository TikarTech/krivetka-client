# KRIVETKA CLIENT - Windows media session bridge (System Media Transport Controls).
# Prints one JSON line per update to stdout. Reads commands from the command file (toggle/next/prev/play/pause).
param([string]$CmdFile, [string]$CoverFile)
$ErrorActionPreference = 'SilentlyContinue'
[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
Add-Type -AssemblyName System.Runtime.WindowsRuntime
$asTaskGeneric = ([System.WindowsRuntimeSystemExtensions].GetMethods() | Where-Object { $_.Name -eq 'AsTask' -and $_.GetParameters().Count -eq 1 -and $_.GetParameters()[0].ParameterType.Name -eq 'IAsyncOperation`1' })[0]
function Await($op, [Type]$t) { $task = $asTaskGeneric.MakeGenericMethod($t).Invoke($null, @($op)); [void]$task.Wait(3000); if ($task.IsCompleted) { return $task.Result } return $null }
[void][Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager, Windows.Media.Control, ContentType = WindowsRuntime]
[void][Windows.Storage.Streams.IRandomAccessStreamWithContentType, Windows.Storage.Streams, ContentType = WindowsRuntime]
$mgr = Await ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager]::RequestAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionManager])
if ($null -eq $mgr) { Write-Output '{"error":"SMTC unavailable"}'; exit 2 }
$lastKey = ''; $coverN = 0
while ($true) {
  try {
    if (Test-Path $CmdFile) {
      $cmd = (Get-Content $CmdFile -Raw).Trim(); Remove-Item $CmdFile -Force
      $s = $mgr.GetCurrentSession()
      if ($s) {
        switch ($cmd) {
          'toggle' { [void](Await ($s.TryTogglePlayPauseAsync()) ([bool])) }
          'next'   { [void](Await ($s.TrySkipNextAsync()) ([bool])) }
          'prev'   { [void](Await ($s.TrySkipPreviousAsync()) ([bool])) }
          'play'   { [void](Await ($s.TryPlayAsync()) ([bool])) }
          'pause'  { [void](Await ($s.TryPauseAsync()) ([bool])) }
        }
      }
    }
    $s = $mgr.GetCurrentSession()
    if ($null -eq $s) { Write-Output '{"state":"none"}' }
    else {
      $p = Await ($s.TryGetMediaPropertiesAsync()) ([Windows.Media.Control.GlobalSystemMediaTransportControlsSessionMediaProperties])
      $pb = $s.GetPlaybackInfo(); $tl = $s.GetTimelineProperties()
      $key = "$($p.Title)|$($p.Artist)|$($p.AlbumTitle)"
      $cover = ''
      if ($key -ne $lastKey) {
        $lastKey = $key
        if ($p.Thumbnail) {
          $st = Await ($p.Thumbnail.OpenReadAsync()) ([Windows.Storage.Streams.IRandomAccessStreamWithContentType])
          if ($st) {
            $coverN++; $path = "$CoverFile.$coverN"
            $net = [System.IO.WindowsRuntimeStreamExtensions]::AsStreamForRead($st)
            $fs = [System.IO.File]::Create($path); $net.CopyTo($fs); $fs.Close(); $net.Close()
            $cover = $path
          }
        }
      }
      $o = [ordered]@{
        title = "$($p.Title)"; artist = "$($p.Artist)"; album = "$($p.AlbumTitle)"
        state = "$($pb.PlaybackStatus)"; app = "$($s.SourceAppUserModelId)"
        pos = $tl.Position.TotalSeconds; end = $tl.EndTime.TotalSeconds
        age = ([DateTimeOffset]::Now - $tl.LastUpdatedTime).TotalSeconds
        cover = $cover; key = $key
      }
      Write-Output ($o | ConvertTo-Json -Compress)
    }
  } catch { Write-Output '{"state":"error"}' }
  [Console]::Out.Flush()
  Start-Sleep -Milliseconds 400
}
