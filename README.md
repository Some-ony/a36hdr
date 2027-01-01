# Galaxy Control 15.0

Android app and LSPosed module for the Samsung Galaxy A36 5G.
By Mohammad Asaad Khayata · Telegram [@asaadkhy](https://t.me/asaadkhy)

## Requirements
- SM-A366B (built for A366BXXSDDZK4, Android 17)
- Root (KernelSU or Magisk)
- LSPosed, for HDR and per-app refresh rate

## Features
**Home**
- HDR on/off, refresh rate (120 Hz / 60 Hz / system), camera module status
- Module status and live display information

**Camera** (bundled Asaadkhy Camera module 1.6)
- Core pack: 50MP, Pro video, HDR10+, hyperlapse, 4K60 entry
- Photo: extra photo features, RAW/DNG, AI 50MP and bokeh
- Video: Super Steady 60fps, dual recording, LOG, horizon lock, front Super Steady, hide unbacked modes
- Beta: portrait effects, 20x digital zoom, Camera Assistant features
- All options: search and change the entries of the phone's camera-feature.xml
- Restore stock camera

**Check**
- HDR playback check, Camera2 check per lens, hardware capabilities

**Settings**
- Per-app HDR, and per-app 120/60 Hz
- HDR headroom, cinema mode and other HDR options
- System animation speed
- Arabic and English, light/dark/pitch black, dynamic colour
- Flat, Glass and Liquid styles, vibration feedback
- Save and restore settings
- Kill switch, reboot, reset to defaults

**Also:** Quick Settings refresh rate tile, built-in logs.

## Install
1. Install the APK.
2. In LSPosed enable the module, tick System Framework, Galaxy Control and your apps, then reboot.
3. For camera features: Camera tab, Install module, reboot, choose options, Patch.

## Recovery
- Camera problems: use "Remove all my changes" or "Restore stock camera".
- Hooks: `su -c setprop persist.a36hdr.disable 1`, then reboot.

## Limits
- No system partition is modified.
- Does not turn SDR into real HDR, add Dolby Vision, or raise peak brightness.
- Headroom works by dimming SDR.
- 4K60 may not be real. Front Super Steady likely does not work.
- Changing camera options can crash the camera app. Use at your own risk.
