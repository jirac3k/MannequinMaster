package dev.mannequinmaster;

import java.util.Locale;

/** Slots are {left, forward} offsets from the owner (forward negative = behind). */
enum Formation {
    LINE, COLUMN, WEDGE, CIRCLE, GRID, RING;

    static Formation parse(String s) {
        try { return valueOf(s.toUpperCase(Locale.ROOT)); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException("formation must be line, column, wedge, circle, grid or ring"); }
    }

    Formation next() { return values()[(ordinal() + 1) % values().length]; }

    double[] slot(int i, int n, double s) {
        switch (this) {
            case LINE:   return new double[]{(i - (n - 1) / 2.0) * s, -2};
            case COLUMN: return new double[]{0, -2 - i * s};
            case WEDGE: {
                if (i == 0) return new double[]{0, -2};
                int row = (i + 1) / 2;
                return new double[]{(i % 2 == 1 ? 1 : -1) * row * s, -2 - row * s};
            }
            case CIRCLE: {   // behind you in a half circle
                double r = Math.max(3, n * s / Math.PI);
                double a = Math.PI * (i + 0.5) / Math.max(1, n) + Math.PI / 2;
                return new double[]{Math.sin(a - Math.PI / 2) * r, -Math.abs(Math.cos(a - Math.PI / 2)) * r - 1};
            }
            case RING: { // all the way around you
                double r = Math.max(3, n * s / (2 * Math.PI));
                double a = 2 * Math.PI * i / Math.max(1, n);
                return new double[]{Math.sin(a) * r, Math.cos(a) * r};
            }
            default: {   // GRID
                int cols = (int) Math.ceil(Math.sqrt(n));
                return new double[]{((i % cols) - (cols - 1) / 2.0) * s, -2 - (i / cols) * s};
            }
        }
    }
}
