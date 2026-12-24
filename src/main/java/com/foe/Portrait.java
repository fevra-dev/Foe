package com.foe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The portrait renderer (spec addendum 14): a flat software render of a lit model into a square image, with a
 * transparent background. Painter's algorithm (faces sorted far to near, no z-buffer), orthographic, straight on,
 * except a body on all fours, which is seen from the side or from above ({@link View}, addenda 19 and 20).
 * A textured face draws grey at its light level. Pure: it takes the model's arrays, never the client, so it is tested
 * without one and can run on any thread.
 */
final class Portrait
{
	/**
	 * A body is low (on all fours) only when its height is under this share of its length. Measured in game
	 * (addendum 21): a lesser demon's wings and tail make it 5% longer than tall (0.95) though it stands, and a
	 * hellhound is 0.73.
	 */
	static final double LOW = 0.85;
	/**
	 * A body is compact when its longest side is at most this many times its shortest, and is drawn whole from the
	 * front: a rock crab is 123 x 112 x 124, and no crop shows it (addendum 22).
	 */
	static final double COMPACT = 1.25;
	/**
	 * Spec addendum 23 (G4): a low body is seen from above only when it is flat (height under this share of its
	 * width): spiders 0.16 to 0.24, krakens 0.21 to 0.30, and 0.32 keeps the spined kraken (0.304). Birds, gryphons,
	 * frogs and cockatrices (0.13 to 0.79) fail this or SQUARE, and go to the side, where their face is.
	 */
	static final double FLAT = 0.32;
	/** ...and square (length at least this share of its width): legs spread all round, not wings or a long body. */
	static final double SQUARE = 0.85;
	/**
	 * ...unless it is at least this many times as tall as it is long where it is thick ({@code bodyLength}): it stands,
	 * and only a spear, a club or a tail made it long.
	 */
	static final double STANDS = 1.25;
	/** The centre line's half thickness, as a share of the body's half width: a snout is on it, a held blade is not. */
	static final double CENTRE = 0.1;
	/** A low body is broad, and its legs are counted, when its height is under this share of its width. */
	static final double BROAD = 0.7;
	/**
	 * Legs out to the sides: a line along the body crosses at least this many of them, on average, seen from above.
	 * Over the saved gallery, kalphites, crabs, araxytes and spiders 2.06 to 3.2; birds, wyverns and frogs 1.0 to 1.9.
	 */
	static final double LEGS = 2.0;
	/**
	 * A face at least this see-through is hidden, like one marked -2. Over the saved gallery, 254 marks an invisible
	 * box (the Moons, Vardorvis, the Wardens, the skeletal wyverns); at 250 a face is 2% there.
	 */
	static final int GONE = 250;
	/**
	 * The solid faces alone frame a model when they cover at least this share of it: a dragon's body does (0.64 and up;
	 * its wing membranes are see-through), a ghost's or an ice giant's solid scraps do not (0 to 0.23).
	 */
	static final double SOLID = 0.25;
	private static final int SUPERSAMPLE = 4;
	/** The client's default brightness [assumed: the middle of its 0.6 to 0.9 brightness steps]. */
	private static final double GAMMA = 0.8;

	/** A lit model's arrays, copied off the client. {@code head}: a chathead, drawn whole; else a body, cropped. */
	static final class Mesh
	{
		final float[] x, y, z;
		final int[] a, b, c;
		/** The client's 16-bit HSL per face (for a textured face, its light level). */
		final int[] colours1;
		/** -2 marks a hidden face; may be null. */
		final int[] colours3;
		/** -1 for an untextured face; null when the model has no textures. */
		final short[] textures;
		/**
		 * Per face, 0 (solid) to 255 (gone), as the game stores it; null when the model has none. Spec addendum 23:
		 * the direction is checked against the in-game gallery (2026-10-16), where the Moons' black squares fade.
		 */
		final byte[] transparencies;
		final int faces;
		final boolean head;

		Mesh(float[] x, float[] y, float[] z, int[] a, int[] b, int[] c, int[] colours1, int[] colours3,
			short[] textures, int faces, boolean head)
		{
			this(x, y, z, a, b, c, colours1, colours3, textures, null, faces, head);
		}

		Mesh(float[] x, float[] y, float[] z, int[] a, int[] b, int[] c, int[] colours1, int[] colours3,
			short[] textures, byte[] transparencies, int faces, boolean head)
		{
			this.x = x;
			this.y = y;
			this.z = z;
			this.a = a;
			this.b = b;
			this.c = c;
			this.colours1 = colours1;
			this.colours3 = colours3;
			this.textures = textures;
			this.transparencies = transparencies;
			this.faces = faces;
			this.head = head;
		}
	}

	/** How a model is looked at, from its width (x), height (y) and length (z). Addenda 19 and 20. */
	enum View
	{
		/** A chathead: from the front, whole. */
		CHATHEAD,
		/** A compact body, no side much longer than another (a rock crab): from the front, whole. */
		WHOLE,
		/** A body at least {@link #LOW} times as tall as it is long, or that stands ({@link #STANDS}): from the front,
		 * framed on its head. */
		UPRIGHT,
		/** Every other low body (height under {@link #LOW} of its length: rat, frog, bird, dragon): from the side,
		 * framed on its head. */
		SIDE,
		/** Low, and flat and square ({@link #FLAT}, {@link #SQUARE}) or with {@link #LEGS} out to its sides (a spider, a
		 * scorpion, a kalphite): from above, whole. */
		TOP;

		static View of(boolean head, double width, double height, double length)
		{
			if (head)
			{
				return CHATHEAD;
			}
			double shortest = Math.min(width, Math.min(height, length));
			double longest = Math.max(width, Math.max(height, length));
			if (shortest > 0 && longest <= COMPACT * shortest)
			{
				return WHOLE;
			}
			if (height >= LOW * length)
			{
				return UPRIGHT;
			}
			return height < FLAT * width && length >= SQUARE * width ? TOP : SIDE;
		}
	}

	private Portrait()
	{
	}

	/**
	 * The view for this model. A low body that stands {@link #STANDS} times as tall as it is long where it is
	 * thick, on its centre line, is upright after all: a tribesman's spear, held forward, made it long (spec revision
	 * G11). A low, broad one with {@link #LEGS} out to its sides is seen from above: from the side it is a
	 * tangle of forelegs (G12).
	 */
	private static View view(Mesh m, double[] e, List<Integer> faces)
	{
		View view = View.of(m.head, e[1] - e[0], e[3] - e[2], e[5] - e[4]);
		if (view != View.SIDE && view != View.TOP)
		{
			return view;
		}
		if (e[3] - e[2] < BROAD * (e[1] - e[0]))
		{
			PortraitFrame.Outline above = PortraitFrame.outline(m.x, m.z, m.a, m.b, m.c, faces);
			if (above != null && PortraitFrame.stretches(above) >= LEGS)
			{
				return View.TOP;
			}
		}
		PortraitFrame.Outline side = PortraitFrame.outline(m.z, m.y, m.a, m.b, m.c, central(m, faces));
		return side != null && e[3] - e[2] >= STANDS * PortraitFrame.bodyLength(side) ? View.UPRIGHT : view;
	}

	/** The faces that reach the centre line: x 0, to within {@link #CENTRE} of the half width. */
	private static List<Integer> central(Mesh m, List<Integer> faces)
	{
		double half = 0;
		for (int f : faces)
		{
			for (int v : new int[]{m.a[f], m.b[f], m.c[f]})
			{
				half = Math.max(half, Math.abs(m.x[v]));
			}
		}
		List<Integer> in = new ArrayList<>();
		for (int f : faces)
		{
			double low = Math.min(m.x[m.a[f]], Math.min(m.x[m.b[f]], m.x[m.c[f]]));
			double high = Math.max(m.x[m.a[f]], Math.max(m.x[m.b[f]], m.x[m.c[f]]));
			if (low <= CENTRE * half && high >= -CENTRE * half)
			{
				in.add(f);
			}
		}
		return in;
	}

	/** The smallest z of these faces: where they begin, from the front. */
	private static double front(Mesh m, List<Integer> faces)
	{
		double front = Double.POSITIVE_INFINITY;
		for (int f : faces)
		{
			front = Math.min(front, Math.min(m.z[m.a[f]], Math.min(m.z[m.b[f]], m.z[m.c[f]])));
		}
		return front;
	}

	/** The faces the player can see. */
	private static List<Integer> drawable(Mesh m)
	{
		List<Integer> faces = new ArrayList<>();
		for (int f = 0; f < m.faces; f++)
		{
			if (!hidden(m, f))
			{
				faces.add(f);
			}
		}
		return faces;
	}

	/** The view this model gets and its extents, for the debug log: what a new monster type was drawn as. */
	static String describe(Mesh m)
	{
		double[] e = extents(m);
		if (e == null)
		{
			return "no drawable face";
		}
		Framing fr = framing(m);
		return (fr == null ? "flat" : fr.view) + " (width " + Math.round(e[1] - e[0])
			+ ", height " + Math.round(e[3] - e[2]) + ", length " + Math.round(e[5] - e[4]) + ")";
	}

	/** {minX, maxX, minY, maxY, minZ, maxZ} over the drawable faces, or null when there is none. */
	private static double[] extents(Mesh m)
	{
		double[] e = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE,
			-Double.MAX_VALUE};
		boolean any = false;
		for (int f = 0; f < m.faces; f++)
		{
			if (hidden(m, f))
			{
				continue;
			}
			any = true;
			for (int v : new int[]{m.a[f], m.b[f], m.c[f]})
			{
				e[0] = Math.min(e[0], m.x[v]);
				e[1] = Math.max(e[1], m.x[v]);
				e[2] = Math.min(e[2], m.y[v]);
				e[3] = Math.max(e[3], m.y[v]);
				e[4] = Math.min(e[4], m.z[v]);
				e[5] = Math.max(e[5], m.z[v]);
			}
		}
		return any ? e : null;
	}

	/** What {@link #render} draws: the view, its faces, their projection, and the square it shows. */
	static final class Framing
	{
		final View view;
		final Integer[] faces;
		final float[] across, down, depth;
		final PortraitFrame.Square square;

		Framing(View view, Integer[] faces, float[] across, float[] down, float[] depth, PortraitFrame.Square square)
		{
			this.view = view;
			this.faces = faces;
			this.across = across;
			this.down = down;
			this.depth = depth;
			this.square = square;
		}
	}

	/** How this mesh is framed (spec addendum 23), or null when it gets no portrait. */
	static Framing framing(Mesh m)
	{
		double[] e = extents(m);
		if (e == null || e[3] - e[2] <= 0)
		{
			return null; // nothing drawn, or a ground decal with no height (the Shadow, the Suspicious water)
		}
		List<Integer> drawable = drawable(m);
		List<Integer> solid = new ArrayList<>();
		for (int f : drawable)
		{
			if (alpha(m, f) == 255)
			{
				solid.add(f);
			}
		}
		// The view (addenda 19 and 20). From the side the screen's horizontal is the model's z and the depth its x;
		// from above the screen's vertical is z (the front, smaller z, at the top) and the depth is y.
		View view = view(m, e, drawable);
		float[] across = view == View.SIDE ? m.z : m.x;
		float[] down = view == View.TOP ? m.z : m.y;
		float[] depth = view == View.SIDE ? m.x : view == View.TOP ? m.y : m.z;
		PortraitFrame.Outline o = PortraitFrame.outline(across, down, m.a, m.b, m.c, drawable);
		if (o == null)
		{
			return null;
		}
		PortraitFrame.Outline body = PortraitFrame.outline(across, down, m.a, m.b, m.c, solid);
		if (body != null && body.area() >= SOLID * o.area()
			&& !(view == View.UPRIGHT && PortraitFrame.headless(body)))
		{
			o = body;
		}
		PortraitFrame.Square square;
		if (view == View.UPRIGHT)
		{
			square = PortraitFrame.upright(o);
		}
		else if (view == View.SIDE)
		{
			square = PortraitFrame.side(o, front(m, central(m, drawable)));
		}
		else
		{
			square = PortraitFrame.whole(o);
		}
		return new Framing(view, drawable.toArray(new Integer[0]), across, down, depth, square);
	}

	/** The portrait, {@code size} pixels square, or null when the mesh gets none. */
	static BufferedImage render(Mesh m, int size)
	{
		Framing fr = framing(m);
		if (fr == null)
		{
			return null;
		}
		Integer[] faces = fr.faces;
		float[] across = fr.across, down = fr.down, depth = fr.depth;
		// Far first: the spike's yaw-0 dumps showed every model's front with this order (docs/probe/portrait.md).
		// From the side the depth is x, from above it is y (smaller y is up, nearer the eye): the same rule along it.
		Arrays.sort(faces, (p, q) -> Double.compare(
			depth[m.a[q]] + depth[m.b[q]] + depth[m.c[q]],
			depth[m.a[p]] + depth[m.b[p]] + depth[m.c[p]]));

		int big = size * SUPERSAMPLE;
		double scale = (big - 2.0 * SUPERSAMPLE) / Math.max(fr.square.side, 1);
		double offX = SUPERSAMPLE - fr.square.left * scale;
		double offY = SUPERSAMPLE - fr.square.top * scale;

		BufferedImage hi = new BufferedImage(big, big, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = hi.createGraphics();
		int[] xs = new int[3];
		int[] ys = new int[3];
		for (int f : faces)
		{
			int[] vs = {m.a[f], m.b[f], m.c[f]};
			for (int k = 0; k < 3; k++)
			{
				xs[k] = (int) Math.round(across[vs[k]] * scale + offX);
				ys[k] = (int) Math.round(down[vs[k]] * scale + offY); // the client's y points down: head at the top
			}
			boolean textured = m.textures != null && m.textures[f] != -1;
			int rgb = textured ? grey(m.colours1[f]) : hslToRgb(m.colours1[f]);
			g.setColor(new Color(alpha(m, f) << 24 | rgb, true));
			g.fillPolygon(xs, ys, 3);
		}
		g.dispose();

		BufferedImage out = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		Graphics2D o = out.createGraphics();
		o.drawImage(hi.getScaledInstance(size, size, Image.SCALE_AREA_AVERAGING), 0, 0, null);
		o.dispose();
		return out;
	}

	/** A face the player never sees: marked -2 by the client, or see-through to {@link #GONE}. */
	private static boolean hidden(Mesh m, int f)
	{
		return m.colours3 != null && m.colours3[f] == -2 || 255 - alpha(m, f) >= GONE;
	}

	/** A face's opacity, 0 to 255: its transparency turned round (spec addendum 23). */
	static int alpha(Mesh m, int f)
	{
		return m.transparencies == null ? 255 : 255 - (m.transparencies[f] & 255);
	}

	/** A textured face's colour holds only its light level, 0 to 127. */
	static int grey(int light)
	{
		int v = gamma((light & 127) / 127.0);
		return v << 16 | v << 8 | v;
	}

	/** The client's 16-bit HSL (6 bits hue, 3 saturation, 7 lightness) to RGB. */
	static int hslToRgb(int hsl)
	{
		double h = ((hsl >> 10) & 63) / 64.0 + 0.0078125;
		double s = ((hsl >> 7) & 7) / 8.0 + 0.0625;
		double l = (hsl & 127) / 128.0;
		double q = l < 0.5 ? l * (1 + s) : l + s - l * s;
		double p = 2 * l - q;
		return gamma(hue(p, q, h + 1 / 3.0)) << 16 | gamma(hue(p, q, h)) << 8 | gamma(hue(p, q, h - 1 / 3.0));
	}

	private static double hue(double p, double q, double t)
	{
		if (t < 0)
		{
			t += 1;
		}
		if (t > 1)
		{
			t -= 1;
		}
		if (t < 1 / 6.0)
		{
			return p + (q - p) * 6 * t;
		}
		if (t < 1 / 2.0)
		{
			return q;
		}
		if (t < 2 / 3.0)
		{
			return p + (q - p) * (2 / 3.0 - t) * 6;
		}
		return p;
	}

	private static int gamma(double c)
	{
		return (int) Math.min(255, Math.round(Math.pow(Math.max(0, c), GAMMA) * 256));
	}
}
