package com.pryuan.mcslime.client.render;

/**
 * 把一塊臉的貼花（四個角，每個角 x、y、r、g、b、a）沿格子線和每格的對角線（左下到右上）切開，
 * 切完每一塊都落在一個小三角形裡，貼到 FaceSurface.facets 的格子平面上是平的。
 * 兩塊貼花的共用邊會切出一模一樣的點，所以不會有縫。
 */
final class FaceCellCutter {
    private static final int N = 6, MAX = 16;   // 四邊形切過上下左右和對角線，最多 9 個角
    private final float cell;
    float[][] piece = new float[64][];
    int[] corners = new int[64];
    int pieces;
    private final float[] in = new float[MAX * N], rest = new float[MAX * N], col = new float[MAX * N], colRest = new float[MAX * N],
            row = new float[MAX * N], low = new float[MAX * N], high = new float[MAX * N], point = new float[N];
    private int nLow, nHigh;
    private float x0, y0;

    /** cell：格子邊長，用 2 的次方（0.25、0.5、1），格線的座標才會剛好。 */
    FaceCellCutter(float cell) { this.cell = cell; }

    float cell() { return cell; }

    /** q：SlimeFace 的四邊形（圖層 + 4 個角）。結果在 piece[0..pieces)，每塊是凸多邊形，有 corners[k] 個角。 */
    void cut(float[] q) {
        pieces = 0;
        if (convex(q)) {
            System.arraycopy(q, 1, in, 0, 4 * N);
            columns(4);
        } else {                                  // 折到的四邊形：照遊戲的畫法分成兩個三角形
            System.arraycopy(q, 1, in, 0, 3 * N);
            columns(3);
            System.arraycopy(q, 1 + 2 * N, in, 0, 2 * N);
            System.arraycopy(q, 1, in, 2 * N, N);
            columns(3);
        }
    }

    private static boolean convex(float[] q) {
        boolean left = false, right = false;
        for (int v = 0; v < 4; v++) {
            int a = 1 + v * N, b = 1 + (v + 1) % 4 * N, c = 1 + (v + 2) % 4 * N;
            float turn = (q[b] - q[a]) * (q[c + 1] - q[b + 1]) - (q[b + 1] - q[a + 1]) * (q[c] - q[b]);
            if (turn > 0) left = true;
            else if (turn < 0) right = true;
        }
        return !(left && right);
    }

    private void columns(int n) {
        float end = max(in, n, 0);
        for (float x = lineAfter(in, n, 0); x < end; x += cell) {
            split(in, n, 0, x, col, rest);
            n = nHigh;
            System.arraycopy(rest, 0, in, 0, n * N);
            rows(nLow);
        }
        System.arraycopy(in, 0, col, 0, n * N);
        rows(n);
    }

    private void rows(int n) {
        if (n < 3) return;
        float end = max(col, n, 1);
        for (float y = lineAfter(col, n, 1); y < end; y += cell) {
            split(col, n, 1, y, row, colRest);
            n = nHigh;
            System.arraycopy(colRest, 0, col, 0, n * N);
            halves(nLow);
        }
        System.arraycopy(col, 0, row, 0, n * N);
        halves(n);
    }

    /** row 裡的一塊已經在同一格裡：再沿對角線分兩半。 */
    private void halves(int n) {
        if (n < 3) return;
        float cx = 0f, cy = 0f;
        for (int v = 0; v < n; v++) { cx += row[v * N]; cy += row[v * N + 1]; }
        x0 = (float) Math.floor(cx / n / cell) * cell;
        y0 = (float) Math.floor(cy / n / cell) * cell;
        split(row, n, 2, 0f, low, high);
        int h = nHigh;
        keep(low, nLow);
        keep(high, h);
    }

    private void keep(float[] p, int n) {
        if (n < 3 || flat(p, n)) return;
        if (pieces == piece.length) {
            piece = java.util.Arrays.copyOf(piece, pieces * 2);
            corners = java.util.Arrays.copyOf(corners, pieces * 2);
        }
        if (piece[pieces] == null) piece[pieces] = new float[MAX * N];
        System.arraycopy(p, 0, piece[pieces], 0, n * N);
        corners[pieces++] = n;
    }

    private static boolean flat(float[] p, int n) {
        float area = 0f;
        for (int v = 1; v < n - 1; v++) area += Math.abs((p[v * N] - p[0]) * (p[v * N + 7] - p[1]) - (p[v * N + 1] - p[1]) * (p[v * N + 6] - p[0]));
        return area < 1e-9f;
    }

    private float lineAfter(float[] p, int n, int axis) {
        float m = Float.MAX_VALUE;
        for (int v = 0; v < n; v++) m = Math.min(m, p[v * N + axis]);
        return ((float) Math.floor(m / cell) + 1f) * cell;
    }

    private static float max(float[] p, int n, int axis) {
        float m = -Float.MAX_VALUE;
        for (int v = 0; v < n; v++) m = Math.max(m, p[v * N + axis]);
        return m;
    }

    /** 這個角在線的哪一邊（0 = 剛好在線上）。line：0 直線 x = at、1 橫線 y = at、2 這一格的對角線。 */
    private float side(float[] p, int o, int line, float at) {
        return line == 2 ? (p[o] - x0) - (p[o + 1] - y0) : p[o + line] - at;
    }

    private void split(float[] p, int n, int line, float at, float[] lo, float[] hi) {
        nLow = nHigh = 0;
        for (int v = 0; v < n; v++) {
            int a = v * N, b = (v + 1) % n * N;
            float da = side(p, a, line, at), db = side(p, b, line, at);
            if (da <= 0f) System.arraycopy(p, a, lo, nLow++ * N, N);
            if (da >= 0f) System.arraycopy(p, a, hi, nHigh++ * N, N);
            if (da < 0f && db > 0f || da > 0f && db < 0f) {
                boolean swap = p[a] > p[b] || p[a] == p[b] && p[a + 1] > p[b + 1];   // 一律從同一端算，隔壁那塊反著走也切在同一點
                int s = swap ? b : a, e = swap ? a : b;
                float t = swap ? db / (db - da) : da / (da - db);
                for (int k = 0; k < N; k++) point[k] = p[s + k] + (p[e + k] - p[s + k]) * t;
                if (line < 2) point[line] = at;
                System.arraycopy(point, 0, lo, nLow++ * N, N);
                System.arraycopy(point, 0, hi, nHigh++ * N, N);
            }
        }
    }
}
