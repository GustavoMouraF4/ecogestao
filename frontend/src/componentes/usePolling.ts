import { useCallback, useEffect, useRef, useState } from 'react';

/**
 * Busca periódica (3 s) e ao voltar o foco à aba. É o que faz o painel refletir o evento
 * propagado sem nenhuma ação do usuário (SPEC, seção 13, passo 4).
 */
export function usePolling<T>(buscar: () => Promise<T>, intervaloMs = 3000) {
  const [dados, setDados] = useState<T | null>(null);
  const [erro, setErro] = useState<string | null>(null);
  const ref = useRef(buscar);
  ref.current = buscar;

  const recarregar = useCallback(async () => {
    try {
      setDados(await ref.current());
      setErro(null);
    } catch (e) {
      setErro((e as Error).message);
    }
  }, []);

  useEffect(() => {
    recarregar();
    const id = window.setInterval(recarregar, intervaloMs);
    const foco = () => document.visibilityState === 'visible' && recarregar();
    document.addEventListener('visibilitychange', foco);
    window.addEventListener('focus', foco);
    return () => {
      window.clearInterval(id);
      document.removeEventListener('visibilitychange', foco);
      window.removeEventListener('focus', foco);
    };
  }, [recarregar, intervaloMs]);

  return { dados, erro, recarregar };
}
