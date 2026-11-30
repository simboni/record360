# Record360

Desktop recording studio with an Android companion direction.

## Stack
Electron, React, TypeScript, Vite. Screen capture uses Electron desktopCapturer and MediaRecorder. Android capture will use MediaProjection with explicit permission and foreground service.

## Run
Install Node.js 20+, then run npm install and npm run dev. Build with npm run build; package with npm run package.

This first commit establishes the desktop studio and app structure. QR pairing UI is a foundation; LAN signaling and native Android streaming remain implementation milestones.

## LAN pairing milestone

The desktop app starts an authenticated WebSocket listener on the local network and displays its address and pairing token in **Mobile Connect**. In the Android companion, paste the complete `ws://…/?token=…` address and tap **Connect to Record360**. Both devices must be on the same Wi-Fi/LAN; allow Record360 through the macOS firewall if prompted.

This milestone confirms device pairing and a desktop connection status. It does **not yet transmit Android screen frames** to the desktop; video transport and live phone preview remain the next implementation step. The Android companion requires an Android Studio/Gradle build to install on a phone.
