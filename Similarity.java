package app.nazar.media.preview;

import java.util.ArrayDeque;

// A rolling set of small, in-memory image summaries. Each photo can appear once per round.
final class Similarity<T> {
    private static final int WINDOW = 4096;
    private final ArrayDeque<Sample<T>> recent = new ArrayDeque<>();

    private static final class Sample<T> {
        final T item;
        final int[] rgb;
        final long mask;
        final int mean;
        final boolean detailed;

        Sample(T item, int[] pixels) {
            this.item = item;
            rgb = pixels;
            int sum = 0;
            int[] light = new int[64];
            for (int i = 0; i < 64; i++) {
                int p = pixels[i];
                light[i] = (77 * ((p >> 16) & 255) + 150 * ((p >> 8) & 255) + 29 * (p & 255)) >> 8;
                sum += light[i];
            }
            mean = sum / 64;
            long bits = 0;
            int contrast = 0;
            for (int i = 0; i < 64; i++) {
                if (light[i] > mean) bits |= 1L << i;
                contrast += Math.abs(light[i] - mean);
            }
            mask = bits;
            detailed = contrast >= 64 * 8;
        }

        int distance(Sample<T> other) {
            int changed = Long.bitCount(mask ^ other.mask);
            int exposure = mean - other.mean;
            if (changed > 10 || Math.abs(exposure) > 40) return Integer.MAX_VALUE;
            int error = 0;
            for (int i = 0; i < 64; i++) {
                for (int shift = 0; shift <= 16; shift += 8) {
                    int diff = ((rgb[i] >> shift) & 255) - ((other.rgb[i] >> shift) & 255);
                    error += Math.abs(diff - exposure);
                }
                if (error > 192 * 18) return Integer.MAX_VALUE;
            }
            return error + 128 * changed;
        }
    }

    T offer(T item, int[] pixels) {
        Sample<T> sample = new Sample<>(item, pixels);
        if (!sample.detailed) return null;
        Sample<T> best = null;
        int score = Integer.MAX_VALUE;
        for (Sample<T> other : recent) {
            int distance = sample.distance(other);
            if (distance < score) {
                score = distance;
                best = other;
            }
        }
        if (best != null) {
            recent.remove(best);
            return best.item;
        }
        if (recent.size() >= WINDOW) recent.removeFirst();
        recent.addLast(sample);
        return null;
    }
}
