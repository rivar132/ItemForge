package com.itemforge;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Parses &-codes / &#hex, applies gradients, and produces SNBT text components. Pure Java. */
public final class TextUtil {
	private TextUtil() {}

	public static final int[] PALETTE = {
			0x000000, 0x0000AA, 0x00AA00, 0x00AAAA, 0xAA0000, 0xAA00AA, 0xFFAA00, 0xAAAAAA,
			0x555555, 0x5555FF, 0x55FF55, 0x55FFFF, 0xFF5555, 0xFF55FF, 0xFFFF55, 0xFFFFFF
	};

	public record Seg(String text, int color, boolean bold, boolean italic, boolean underline, boolean strike, boolean obf) {
		boolean sameStyle(Seg o) {
			return color == o.color && bold == o.bold && italic == o.italic
					&& underline == o.underline && strike == o.strike && obf == o.obf;
		}
	}

	private record Raw(int cp, Integer color, boolean b, boolean i, boolean u, boolean s, boolean o) {}

	public static List<Seg> build(String src, boolean b, boolean i, boolean u, boolean s, boolean o,
								  ItemModel.ColorMode mode, List<Integer> stops) {
		int[] cps = src.codePoints().toArray();
		List<Raw> raws = new ArrayList<>();
		Integer col = null;
		boolean cb = b, ci = i, cu = u, cs = s, co = o;
		for (int p = 0; p < cps.length; p++) {
			int c = cps[p];
			if (c == '&' && p + 1 < cps.length) {
				int n = Character.toLowerCase(cps[p + 1]);
				if (n == '#' && p + 7 < cps.length) {
					Integer hex = hex6(cps, p + 2);
					if (hex != null) {
						col = hex; cb = b; ci = i; cu = u; cs = s; co = o;
						p += 7;
						continue;
					}
				}
				int d = Character.digit(n, 16);
				if (d >= 0) {
					col = PALETTE[d]; cb = b; ci = i; cu = u; cs = s; co = o;
					p += 1;
					continue;
				}
				boolean handled = true;
				switch (n) {
					case 'k' -> co = true;
					case 'l' -> cb = true;
					case 'm' -> cs = true;
					case 'n' -> cu = true;
					case 'o' -> ci = true;
					case 'r' -> { col = null; cb = b; ci = i; cu = u; cs = s; co = o; }
					default -> handled = false;
				}
				if (handled) { p += 1; continue; }
			}
			raws.add(new Raw(c, col, cb, ci, cu, cs, co));
		}

		int nulls = 0;
		for (Raw r : raws) if (r.color() == null) nulls++;
		List<Seg> out = new ArrayList<>();
		int k = 0;
		for (Raw r : raws) {
			int color;
			if (r.color() != null) {
				color = r.color();
			} else {
				switch (mode) {
					case GRADIENT -> color = gradient(stops, nulls <= 1 ? 0 : k / (double) (nulls - 1));
					case RAINBOW -> color = hsv(k / (float) Math.max(nulls, 1));
					default -> color = stops.isEmpty() ? 0xFFFFFF : stops.get(0);
				}
				k++;
			}
			Seg seg = new Seg(new String(Character.toChars(r.cp())), color, r.b(), r.i(), r.u(), r.s(), r.o());
			if (!out.isEmpty() && out.get(out.size() - 1).sameStyle(seg)) {
				Seg prev = out.remove(out.size() - 1);
				seg = new Seg(prev.text() + seg.text(), seg.color(), seg.bold(), seg.italic(), seg.underline(), seg.strike(), seg.obf());
			}
			out.add(seg);
		}
		return out;
	}

	private static Integer hex6(int[] cps, int start) {
		int v = 0;
		for (int j = 0; j < 6; j++) {
			int d = Character.digit(cps[start + j], 16);
			if (d < 0) return null;
			v = (v << 4) | d;
		}
		return v;
	}

	/** Multi-stop gradient, t from 0..1. */
	public static int gradient(List<Integer> stops, double t) {
		if (stops.isEmpty()) return 0xFFFFFF;
		if (stops.size() == 1) return stops.get(0);
		double pos = Math.max(0, Math.min(1, t)) * (stops.size() - 1);
		int idx = Math.min((int) pos, stops.size() - 2);
		return lerp(stops.get(idx), stops.get(idx + 1), pos - idx);
	}

	public static int lerp(int a, int b, double t) {
		int r = (int) Math.round(((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
		int g = (int) Math.round(((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
		int bl = (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
		return (r << 16) | (g << 8) | bl;
	}

	public static int hsv(float h) {
		float s = 0.85f, v = 1f;
		float hh = (h - (float) Math.floor(h)) * 6f;
		int i = (int) hh;
		float f = hh - i;
		float p = v * (1 - s), q = v * (1 - f * s), t = v * (1 - (1 - f) * s);
		float r, g, b;
		switch (i % 6) {
			case 0 -> { r = v; g = t; b = p; }
			case 1 -> { r = q; g = v; b = p; }
			case 2 -> { r = p; g = v; b = t; }
			case 3 -> { r = p; g = q; b = v; }
			case 4 -> { r = t; g = p; b = v; }
			default -> { r = v; g = p; b = q; }
		}
		return ((int) (r * 255) << 16) | ((int) (g * 255) << 8) | (int) (b * 255);
	}

	public static String str(String s) {
		return "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
	}

	/** Text component in SNBT form; root is non-italic so names/lore are not forced italic. */
	public static String toSnbt(List<Seg> segs) {
		StringBuilder sb = new StringBuilder("{text:\"\",italic:false,extra:[");
		for (int k = 0; k < segs.size(); k++) {
			Seg s = segs.get(k);
			if (k > 0) sb.append(',');
			sb.append("{text:").append(str(s.text()))
					.append(",color:\"#").append(String.format(Locale.ROOT, "%06x", s.color())).append('"');
			if (s.bold()) sb.append(",bold:true");
			if (s.italic()) sb.append(",italic:true");
			if (s.underline()) sb.append(",underlined:true");
			if (s.strike()) sb.append(",strikethrough:true");
			if (s.obf()) sb.append(",obfuscated:true");
			sb.append('}');
		}
		return sb.append("]}").toString();
	}
}
