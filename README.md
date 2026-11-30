# Record360

Desktop recording studio with an Android companion direction.

## Stack
Electron, React, TypeScript, Vite. Screen capture uses Electron desktopCapturer and MediaRecorder. Android capture will use MediaProjection with explicit permission and foreground service.

## Run
Install Node.js 20+, then run npm install and npm run dev. Build with npm run build; package with npm run package.

This first commit establishes the desktop studio and app structure. QR pairing UI is a foundation; LAN signaling and native Android streaming remain implementation milestones.