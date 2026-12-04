// Ícones copiados do mockup (docs/EcoGestao_telas.html).

export const Chama = ({ t = 15 }: { t?: number }) => (
  <svg width={t} height={t} viewBox="0 0 24 24" fill="#E8734A"><path d="M12 2c3.5 4.5 6 7 6 11a6 6 0 1 1-12 0c0-4 2.5-6.5 6-11Z" /><path d="M12 11.2c1.6 2 2.6 3.1 2.6 4.6a2.6 2.6 0 1 1-5.2 0c0-1.5 1-2.6 2.6-4.6Z" fill="#FBD9C8" /></svg>
);
export const Check = ({ cor = '#5B7A26', t = 19, espessura = 2.1 }: { cor?: string; t?: number; espessura?: number }) => (
  <svg width={t} height={t} viewBox="0 0 24 24" fill="none" stroke={cor} strokeWidth={espessura} strokeLinecap="round" strokeLinejoin="round"><path d="M20 6 9 17l-5-5" /></svg>
);
export const Folha = ({ cor = '#2F7A4F', t = 20 }: { cor?: string; t?: number }) => (
  <svg width={t} height={t} viewBox="0 0 24 24" fill="none" stroke={cor} strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round"><path d="M11 20A7 7 0 0 1 9.8 6.1C15.5 5 17 4.48 19 2c1 2 2 4.18 2 8 0 5.5-4.78 10-10 10Z" /><path d="M2 21c0-3 1.85-5.36 5.08-6C9.5 14.52 12 13 13 12" /></svg>
);
export const Pessoas = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#8A6400" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round"><path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" /><circle cx="9" cy="7" r="4" /><path d="M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75" /></svg>
);
export const Medalha = () => (
  <svg width="21" height="21" viewBox="0 0 24 24" fill="none" stroke="#C89020" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round"><circle cx="12" cy="8" r="6" /><path d="M15.5 13.5 17 22l-5-3-5 3 1.5-8.5" /></svg>
);
export const Cadeado = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#9A9B8A" strokeWidth="2" strokeLinecap="round"><rect x="4" y="11" width="16" height="10" rx="2" /><path d="M8 11V7a4 4 0 0 1 8 0v4" /></svg>
);
export const Mais = ({ cor = '#F7F6EE' }: { cor?: string }) => (
  <svg width="17" height="17" viewBox="0 0 24 24" fill="none" stroke={cor} strokeWidth="2.4" strokeLinecap="round"><path d="M12 5v14M5 12h14" /></svg>
);
export const Casa = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round"><path d="M3 10.2 12 3l9 7.2V20a1 1 0 0 1-1 1h-5v-6H9v6H4a1 1 0 0 1-1-1z" /></svg>
);
export const Estrela = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round"><path d="M12 2 15 9l7 .5-5.3 4.6L18.2 21 12 17.3 5.8 21l1.5-6.9L2 9.5 9 9z" /></svg>
);
export const Presente = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round" strokeLinejoin="round"><path d="M20 12v9H4v-9M2 7h20v5H2zM12 21V7M12 7H7.5a2.5 2.5 0 0 1 0-5C11 2 12 7 12 7M12 7h4.5a2.5 2.5 0 0 0 0-5C13 2 12 7 12 7" /></svg>
);
export const Perfil = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="1.9" strokeLinecap="round"><circle cx="12" cy="8" r="4" /><path d="M4 21c0-4 3.6-6 8-6s8 2 8 6" /></svg>
);
export const Seta = () => (
  <svg width="19" height="19" viewBox="0 0 24 24" fill="none" stroke="#FFFFFF" strokeWidth="2.4" strokeLinecap="round" strokeLinejoin="round"><path d="M9 20V10a4 4 0 0 1 4-4h6" /><path d="M15 2l4 4-4 4" /></svg>
);
export const CasaSede = () => (
  <svg width="14" height="14" viewBox="-6 -10 12 12"><path d="M-4.2 -3.6 l4.2-4.6 4.2 4.6 v4.1 a.9 .9 0 0 1-.9 .9 h-6.6 a.9 .9 0 0 1-.9-.9 z" fill="#FFFFFF" /></svg>
);
