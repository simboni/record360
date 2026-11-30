export {};
declare global {
  interface Window {
    record360?: {
      getSources: () => Promise<Array<{ id: string; name: string; thumbnail: string }>>;
      getPairing: () => Promise<{ address: string; port: number; token: string; connected: boolean }>;
      onPhoneState: (callback: (state: { connected: boolean; name: string }) => void) => () => void;
    };
  }
}