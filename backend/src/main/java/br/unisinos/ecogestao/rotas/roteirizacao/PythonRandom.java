package br.unisinos.ecogestao.rotas.roteirizacao;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Gerador Mersenne Twister (MT19937) com a mesma semeadura e o mesmo {@code sample()} do
 * {@code random.Random} do CPython.
 *
 * <p>Existe por um único motivo: a partição k-means do artigo (Quadro 7) foi gerada com
 * {@code random.Random(20260101).sample(pontos, k)}. Para que a semente fixa da spec produza
 * os mesmos centroides iniciais aqui, o sorteio precisa ser bit a bit idêntico ao do Python.
 * {@link java.util.Random} usa outro algoritmo e não serve.
 */
final class PythonRandom {

    private static final int N = 624;
    private static final int M = 397;
    private final int[] mt = new int[N];
    private int mti;

    PythonRandom(long seed) {
        if (seed < 0) {
            seed = -seed;
        }
        // CPython: a semente inteira é quebrada em palavras de 32 bits (little-endian)
        List<Integer> chave = new ArrayList<>();
        long s = seed;
        do {
            chave.add((int) (s & 0xFFFFFFFFL));
            s >>>= 32;
        } while (s != 0);
        initByArray(chave.stream().mapToInt(Integer::intValue).toArray());
    }

    private void initGenrand(int s) {
        mt[0] = s;
        for (mti = 1; mti < N; mti++) {
            mt[mti] = 1812433253 * (mt[mti - 1] ^ (mt[mti - 1] >>> 30)) + mti;
        }
    }

    private void initByArray(int[] chave) {
        initGenrand(19650218);
        int i = 1;
        int j = 0;
        int k = Math.max(N, chave.length);
        for (; k > 0; k--) {
            mt[i] = (mt[i] ^ ((mt[i - 1] ^ (mt[i - 1] >>> 30)) * 1664525)) + chave[j] + j;
            i++;
            j++;
            if (i >= N) {
                mt[0] = mt[N - 1];
                i = 1;
            }
            if (j >= chave.length) {
                j = 0;
            }
        }
        for (k = N - 1; k > 0; k--) {
            mt[i] = (mt[i] ^ ((mt[i - 1] ^ (mt[i - 1] >>> 30)) * 1566083941)) - i;
            i++;
            if (i >= N) {
                mt[0] = mt[N - 1];
                i = 1;
            }
        }
        mt[0] = 0x80000000;
    }

    /** genrand_uint32 do CPython, devolvido como long sem sinal. */
    long proximoUint32() {
        int y;
        if (mti >= N) {
            int kk;
            for (kk = 0; kk < N - M; kk++) {
                y = (mt[kk] & 0x80000000) | (mt[kk + 1] & 0x7fffffff);
                mt[kk] = mt[kk + M] ^ (y >>> 1) ^ ((y & 1) != 0 ? 0x9908b0df : 0);
            }
            for (; kk < N - 1; kk++) {
                y = (mt[kk] & 0x80000000) | (mt[kk + 1] & 0x7fffffff);
                mt[kk] = mt[kk + (M - N)] ^ (y >>> 1) ^ ((y & 1) != 0 ? 0x9908b0df : 0);
            }
            y = (mt[N - 1] & 0x80000000) | (mt[0] & 0x7fffffff);
            mt[N - 1] = mt[M - 1] ^ (y >>> 1) ^ ((y & 1) != 0 ? 0x9908b0df : 0);
            mti = 0;
        }
        y = mt[mti++];
        y ^= (y >>> 11);
        y ^= (y << 7) & 0x9d2c5680;
        y ^= (y << 15) & 0xefc60000;
        y ^= (y >>> 18);
        return y & 0xFFFFFFFFL;
    }

    /** getrandbits(k) para 1 <= k <= 32. */
    long getrandbits(int k) {
        if (k < 1 || k > 32) {
            throw new IllegalArgumentException("suportado apenas 1..32 bits");
        }
        return proximoUint32() >>> (32 - k);
    }

    /** _randbelow_with_getrandbits do CPython. */
    int randbelow(int n) {
        int k = 32 - Integer.numberOfLeadingZeros(n); // n.bit_length()
        long r = getrandbits(k);
        while (r >= n) {
            r = getrandbits(k);
        }
        return (int) r;
    }

    /** random.sample(population, k) do CPython 3.11, preservando o ramo usado (pool ou conjunto). */
    <T> List<T> sample(List<T> populacao, int k) {
        int n = populacao.size();
        if (k < 0 || k > n) {
            throw new IllegalArgumentException("amostra maior que a população");
        }
        List<T> resultado = new ArrayList<>(k);
        int setsize = 21;
        if (k > 5) {
            setsize += (int) Math.pow(4, Math.ceil(Math.log(3.0 * k) / Math.log(4)));
        }
        if (n <= setsize) {
            List<T> pool = new ArrayList<>(populacao);
            for (int i = 0; i < k; i++) {
                int j = randbelow(n - i);
                resultado.add(pool.get(j));
                pool.set(j, pool.get(n - i - 1));
            }
        } else {
            Set<Integer> selecionados = new HashSet<>();
            for (int i = 0; i < k; i++) {
                int j = randbelow(n);
                while (selecionados.contains(j)) {
                    j = randbelow(n);
                }
                selecionados.add(j);
                resultado.add(populacao.get(j));
            }
        }
        return resultado;
    }
}
