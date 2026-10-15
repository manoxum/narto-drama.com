export interface Ticket {
  sid: string;
  qr: string;
  expires_at: string;
}
export interface Device {
  sid: string;
  name: string;
  code?: string;
  approved_at: string | null;
  expires_at: string;
}
