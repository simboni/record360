import { contextBridge, ipcRenderer } from "electron";

contextBridge.exposeInMainWorld("record360", {
  getSources: () => ipcRenderer.invoke("record360:sources"),
  getPairing: () => ipcRenderer.invoke("record360:pairing"),
  onPhoneState: (callback: (state: { connected: boolean; name: string }) => void) => {
    const listener = (_event: Electron.IpcRendererEvent, state: { connected: boolean; name: string }) => callback(state);
    ipcRenderer.on("record360:phone-state", listener);
    return () => ipcRenderer.removeListener("record360:phone-state", listener);
  }
});
