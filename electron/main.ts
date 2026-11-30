import { app, BrowserWindow, desktopCapturer, ipcMain, session } from "electron";
import path from "node:path";
import os from "node:os";
import { randomBytes, timingSafeEqual } from "node:crypto";
import { WebSocketServer, WebSocket } from "ws";

const dev = !app.isPackaged;
let mainWindow: BrowserWindow | null = null;
let pairingPort = 0;
const pairingToken = randomBytes(18).toString("hex");
let phoneConnected = false;

function lanAddress(): string {
  const interfaces = os.networkInterfaces();
  // On macOS, en0 is commonly Wi-Fi. Prefer it, then other private IPv4
  // interfaces; never advertise loopback or a self-assigned link-local IP.
  const names = Object.keys(interfaces).sort((a, b) => {
    const rank = (name: string) => name === "en0" ? 0 : name === "en1" ? 1 : 2;
    return rank(a) - rank(b);
  });
  for (const name of names) {
    for (const entry of interfaces[name] ?? []) {
      if (entry.family !== "IPv4" || entry.internal || entry.address.startsWith("169.254.")) continue;
      const octets = entry.address.split(".").map(Number);
      const isPrivate = octets[0] === 10 ||
        (octets[0] === 192 && octets[1] === 168) ||
        (octets[0] === 172 && octets[1] >= 16 && octets[1] <= 31);
      if (isPrivate) return entry.address;
    }
  }
  return "127.0.0.1";
}
function sendPhoneState(connected: boolean, name = "Android device") {
  phoneConnected = connected;
  mainWindow?.webContents.send("record360:phone-state", { connected, name });
}
function open() {
  mainWindow = new BrowserWindow({
    width: 1440, height: 920, minWidth: 1020, minHeight: 680,
    backgroundColor: "#101116",
    webPreferences: {
      preload: path.join(__dirname, "preload.js"),
      contextIsolation: true, nodeIntegration: false, sandbox: true
    }
  });
  if (dev) mainWindow.loadURL("http://127.0.0.1:5173");
  else mainWindow.loadFile(path.join(__dirname, "../dist/index.html"));
  mainWindow.on("closed", () => { mainWindow = null; });
}
app.whenReady().then(async () => {
  session.defaultSession.setDisplayMediaRequestHandler(async (_request, callback) => {
    const sources = await desktopCapturer.getSources({
      types: ["screen", "window"], thumbnailSize: { width: 1600, height: 900 }
    });
    callback({ video: sources[0], audio: "loopback" });
  }, { useSystemPicker: true });

  ipcMain.handle("record360:sources", async () => {
    const sources = await desktopCapturer.getSources({
      types: ["screen", "window"], thumbnailSize: { width: 400, height: 225 }
    });
    return sources.map(source => ({
      id: source.id, name: source.name, thumbnail: source.thumbnail.toDataURL()
    }));
  });
  ipcMain.handle("record360:pairing", () => ({
    address: lanAddress(), port: pairingPort, token: pairingToken, connected: phoneConnected
  }));

  const server = new WebSocketServer({ host: "0.0.0.0", port: 0 });
  await new Promise<void>((resolve, reject) => {
    server.once("listening", resolve);
    server.once("error", reject);
  });
  const address = server.address();
  if (address && typeof address !== "string") pairingPort = address.port;
  server.on("connection", (socket, request) => {
    const url = new URL(request.url ?? "/", "http://localhost");
    const supplied = Buffer.from(url.searchParams.get("token") ?? "");
    const expected = Buffer.from(pairingToken);
    if (supplied.length !== expected.length || !timingSafeEqual(supplied, expected)) {
      socket.close(1008, "Pairing token rejected");
      return;
    }
    socket.on("message", raw => {
      try {
        const message = JSON.parse(raw.toString());
        if (message.type === "hello" && typeof message.name === "string") {
          sendPhoneState(true, message.name.slice(0, 64));
          socket.send(JSON.stringify({ type: "paired", desktop: "Record360", protocol: 1 }));
        }
      } catch { socket.close(1003, "Invalid message"); }
    });
    socket.on("close", () => sendPhoneState(false));
    socket.on("error", () => sendPhoneState(false));
  });

  open();
  app.on("activate", () => { if (!BrowserWindow.getAllWindows().length) open(); });
});
app.on("window-all-closed", () => { if (process.platform !== "darwin") app.quit(); });
