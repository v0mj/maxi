package com.maxi.perf;

import java.util.Arrays;

/** Growable list of floats with the few statistics the dev profiler prints (avg, percentiles, max). */
public final class Series {
	private float[] a = new float[2048];
	private int n;

	public void add(float v) {
		if (n == a.length) a = Arrays.copyOf(a, n * 2);
		a[n++] = v;
	}

	public void clear() { n = 0; }

	public int size() { return n; }

	public float get(int i) { return a[i]; }

	public double sum() {
		double s = 0;
		for (int i = 0; i < n; i++) s += a[i];
		return s;
	}

	public float avg() { return n == 0 ? 0 : (float) (sum() / n); }

	public float max() {
		float m = 0;
		for (int i = 0; i < n; i++) if (a[i] > m) m = a[i];
		return m;
	}

	/** p in 0..1 (0.95 = 95th percentile), nearest rank. */
	public float pct(double p) {
		if (n == 0) return 0;
		float[] c = Arrays.copyOf(a, n);
		Arrays.sort(c);
		return c[Math.min(n - 1, Math.max(0, (int) Math.ceil(p * n) - 1))];
	}

	/** How many values are above the limit. */
	public int countAbove(float limit) {
		int c = 0;
		for (int i = 0; i < n; i++) if (a[i] > limit) c++;
		return c;
	}

	/** "avg 1.23  p95 2.00  p99 3.10  max 8.00" with the given unit text. */
	public String line(String unit) {
		return String.format(java.util.Locale.ROOT, "avg %.2f  p50 %.2f  p95 %.2f  p99 %.2f  max %.2f %s", avg(), pct(0.5), pct(0.95), pct(0.99), max(), unit);
	}
}
