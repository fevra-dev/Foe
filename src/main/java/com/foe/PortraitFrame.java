package com.foe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Spec addendum 23 (docs/superpowers/specs/2026-10-15-portrait-framing-design.md): where a portrait's square goes,
 * found from an outline of the model's faces rather than from its outer extremes, so that a wingtip, horn, spear,
 * spark or shadow no longer decides it. Pure, like {@link Portrait}: arrays in, a square out, any thread.
 */
final class PortraitFrame
{
	/** The outline's longer side, in cells: fine enough for a head, coarse enough to be cheap. */
	static final int GRID = 128;
	/** The share of the outline's filled cells cut from each side when bounding it: a few stray dots move nothing. */
	static final double TRIM = 0.01;
	/** A row is head, not horn or spike, once its central run is this share of the median run (spec section 4). */
	static final double HEAD_MIN = 0.2;
	/** Head and shoulders: the square is this many times the head's size across. */
	static final double SHOULDERS = 2.2;
	/** Space over the head, and ahead of a snout seen from the side, as a share of the square. */
	static final double MARGIN = 0.1;
	/**
	 * An upright body's square is this share of its height, at least and at most (spec revision G10). Under it, a
	 * small piece on top is framed alone (the Spinolyp's spike); over it, a head as wide as the body, or as its horns,
	 * shows the whole monster (the Jungle horror, the black demon).
	 */
	static final double TALL_MIN = 0.25, TALL_MAX = 0.42;
	/**
	 * A body whose height is under SPREAD of its width (a bat, a dwarf with its arms out) is mostly head (G14): its
	 * square may be SPREAD_MAX of its height, and starts at its top, for its ears are off the centre line.
	 */
	static final double SPREAD = 0.5, SPREAD_MAX = 1.5;
	/** A top this many times as wide as the body's median run is its shoulders: see {@link #headless}. */
	static final double HEADLESS = 1.15;
	/** Seen from the side, the square is at least this share of the body's depth: a snout tapers to a point. */
	static final double LONG_MIN = 1.1;
	/** ...and a thin body's (a snake, a small bird) this share of its length, but no more than THIN_DEPTH depths. */
	static final double THIN_LENGTH = 0.3, THIN_DEPTH = 3;
	/** The front share of a side square whose highest point is the head's top: the brow, behind a low snout. */
	static final double BROW = 0.5;

	/** A square, in the view's projected model units. */
	static final class Square
	{
		final double left, top, side;
		/** True when a head-and-shoulders square came out larger than its body allows and was cut to it. */
		final boolean clamped;

		Square(double left, double top, double side, boolean clamped)
		{
			this.left = left;
			this.top = top;
			this.side = side;
			this.clamped = clamped;
		}
	}

	/** The filled cells of a projection: [row][col], row 0 the smallest down, col 0 the smallest across. */
	static final class Outline
	{
		final boolean[][] filled;
		final int rows, cols, count;
		/** Projected units at col 0 and row 0, and per cell (cells are square). */
		final double minX, minY, cell;

		Outline(boolean[][] filled, int rows, int cols, int count, double minX, double minY, double cell)
		{
			this.filled = filled;
			this.rows = rows;
			this.cols = cols;
			this.count = count;
			this.minX = minX;
			this.minY = minY;
			this.cell = cell;
		}

		/** The filled cells' area, in projected units: comparable between outlines whose cells differ in size. */
		double area()
		{
			return count * cell * cell;
		}

		double x(double col)
		{
			return minX + col * cell;
		}

		double y(double row)
		{
			return minY + row * cell;
		}
	}

	private PortraitFrame()
	{
	}

	/** The outline of these faces, projected by across and down; null when they fill no cell at all. */
	static Outline outline(float[] across, float[] down, int[] a, int[] b, int[] c, List<Integer> faces)
	{
		double minX = Double.MAX_VALUE, minY = Double.MAX_VALUE, maxX = -Double.MAX_VALUE, maxY = -Double.MAX_VALUE;
		for (int f : faces)
		{
			for (int v : new int[]{a[f], b[f], c[f]})
			{
				minX = Math.min(minX, across[v]);
				maxX = Math.max(maxX, across[v]);
				minY = Math.min(minY, down[v]);
				maxY = Math.max(maxY, down[v]);
			}
		}
		double cell = Math.max(maxX - minX, maxY - minY) / GRID;
		if (faces.isEmpty() || !(cell > 0))
		{
			return null;
		}
		// less a hair: 100 / (100 / 128) can come out as 128.00000000000003, and must be 128 cells, not 129
		int cols = Math.max(1, (int) Math.ceil((maxX - minX) / cell - 1e-9));
		int rows = Math.max(1, (int) Math.ceil((maxY - minY) / cell - 1e-9));
		BufferedImage mask = new BufferedImage(cols, rows, BufferedImage.TYPE_BYTE_BINARY);
		Graphics2D g = mask.createGraphics();
		g.setColor(Color.WHITE);
		Path2D.Double p = new Path2D.Double();
		for (int f : faces)
		{
			p.reset();
			p.moveTo((across[a[f]] - minX) / cell, (down[a[f]] - minY) / cell);
			p.lineTo((across[b[f]] - minX) / cell, (down[b[f]] - minY) / cell);
			p.lineTo((across[c[f]] - minX) / cell, (down[c[f]] - minY) / cell);
			p.closePath();
			g.fill(p);
		}
		g.dispose();
		Raster r = mask.getRaster();
		boolean[][] filled = new boolean[rows][cols];
		int count = 0;
		for (int row = 0; row < rows; row++)
		{
			for (int col = 0; col < cols; col++)
			{
				if (r.getSample(col, row, 0) != 0)
				{
					filled[row][col] = true;
					count++;
				}
			}
		}
		return count == 0 ? null : new Outline(filled, rows, cols, count, minX, minY, cell);
	}

	/** {left, top, right, bottom}: the filled cells' bounds with {@link #TRIM} of them cut from each side. */
	static double[] trimmed(Outline o)
	{
		int[] perCol = new int[o.cols];
		int[] perRow = new int[o.rows];
		for (int r = 0; r < o.rows; r++)
		{
			for (int c = 0; c < o.cols; c++)
			{
				if (o.filled[r][c])
				{
					perCol[c]++;
					perRow[r]++;
				}
			}
		}
		int cut = (int) (o.count * TRIM);
		return new double[]{o.x(first(perCol, cut)), o.y(first(perRow, cut)), o.x(last(perCol, cut) + 1),
			o.y(last(perRow, cut) + 1)};
	}

	/** The whole body: the trimmed bounds, made square around their centre. */
	static Square whole(Outline o)
	{
		double[] t = trimmed(o);
		double side = Math.max(t[2] - t[0], t[3] - t[1]);
		return new Square((t[0] + t[2] - side) / 2, (t[1] + t[3] - side) / 2, side, false);
	}

	/**
	 * An upright body (spec section 4, revisions G1, G10 and G14): its centre line is {@link #centreColumn}; each
	 * row's run is the filled stretch across that line; the head starts at the first row whose run is
	 * HEAD_MIN of the median run, so a horn or spike above it (thin) and wingtips (off the line) are skipped.
	 */
	static Square upright(Outline o)
	{
		double[] mids = new double[o.rows];
		int[] runs = centreRuns(o, mids);
		int top = headStart(runs);
		List<Integer> band = band(runs, top);
		double centre = 0;
		List<Integer> sizes = new ArrayList<>();
		for (int r : band)
		{
			centre += mids[r];
			sizes.add(runs[r]);
		}
		double[] t = trimmed(o);
		double height = t[3] - t[1];
		double head = median(sizes) * o.cell;
		boolean spread = height < SPREAD * (t[2] - t[0]);
		double most = (spread ? SPREAD_MAX : TALL_MAX) * height;
		double side = size(head, TALL_MIN * height, most);
		return new Square(o.x(centre / band.size()) - side / 2, (spread ? t[1] : o.y(top)) - MARGIN * side, side,
			SHOULDERS * head > most);
	}

	/**
	 * A body seen from the side, the front on the left (spec section 4): each column's run is its tallest filled
	 * stretch; the head starts at the first column from the front whose run is HEAD_MIN of the median run, so a spear
	 * or lance held forward (thin) is skipped. The square starts just ahead of it, so the room goes to the head, and its
	 * top is the brow's; a wing over the brow lifts it at most half a square above the snout. Nothing ahead of from, where
	 * the body's centre line begins, is the head: it is a blade or a foreleg at one side (revision G13).
	 */
	static Square side(Outline o, double from)
	{
		int[] tops = new int[o.cols];
		int[] runs = columnRuns(o, tops);
		int start = (int) Math.max(0, Math.floor((from - o.minX) / o.cell));
		if (start < o.cols && Arrays.stream(runs, start, o.cols).anyMatch(r -> r > 0))
		{
			Arrays.fill(runs, 0, start, 0);
		}
		int front = headStart(runs);
		List<Integer> sizes = new ArrayList<>();
		for (int c : band(runs, front))
		{
			sizes.add(runs[c]);
		}
		double[] t = trimmed(o);
		double most = Math.max(t[2] - t[0], t[3] - t[1]);
		double head = median(sizes) * o.cell;
		double depth = bulk(runs) * o.cell;
		double least = Math.max(LONG_MIN * depth, Math.min(THIN_LENGTH * (t[2] - t[0]), THIN_DEPTH * depth));
		double side = size(head, least, most);
		int top = tops[front];
		for (int c = front; c < o.cols && (c - front) * o.cell < BROW * side; c++)
		{
			top = runs[c] == 0 ? top : Math.min(top, tops[c]);
		}
		double y = Math.max(o.y(top) - MARGIN * side, o.y(tops[front]) - side / 2);
		return new Square(o.x(front) - MARGIN * side, y, side, SHOULDERS * head > most);
	}

	/**
	 * How long a body is where it is thick, from its side outline: from the first to the last column whose run is
	 * HEAD_MIN of the {@link #bulk}. A spear held forward or a thin tail adds nothing.
	 */
	static double bodyLength(Outline o)
	{
		int[] runs = columnRuns(o, new int[o.cols]);
		double min = HEAD_MIN * bulk(runs);
		int first = 0;
		int last = o.cols - 1;
		while (runs[first] < min)
		{
			first++;
		}
		while (runs[last] < min)
		{
			last--;
		}
		return (last - first + 1) * o.cell;
	}

	/**
	 * How many separate stretches a line along the body crosses, on average, in its outline from above: one through a
	 * wing, several through a spider's legs. Lines that cross nothing do not count.
	 */
	static double stretches(Outline o)
	{
		int found = 0;
		int lines = 0;
		for (int c = 0; c < o.cols; c++)
		{
			int before = found;
			for (int r = 0; r < o.rows; r++)
			{
				if (o.filled[r][c] && (r == 0 || !o.filled[r - 1][c]))
				{
					found++;
				}
			}
			if (found > before)
			{
				lines++;
			}
		}
		return (double) found / lines;
	}

	/** The run that half of the filled cells are in runs no longer than: the body's own, however long a thin part is. */
	private static int bulk(int[] runs)
	{
		int[] sorted = runs.clone();
		Arrays.sort(sorted);
		long total = 0;
		for (int r : sorted)
		{
			total += r;
		}
		long sum = 0;
		int i = -1;
		while (2 * sum < total)
		{
			sum += sorted[++i];
		}
		return i < 0 ? 0 : sorted[i];
	}

	/** Each column's tallest filled stretch, and in tops the row it starts at. */
	private static int[] columnRuns(Outline o, int[] tops)
	{
		int[] runs = new int[o.cols];
		for (int c = 0; c < o.cols; c++)
		{
			int r = 0;
			while (r < o.rows)
			{
				if (!o.filled[r][c])
				{
					r++;
					continue;
				}
				int start = r;
				while (r < o.rows && o.filled[r][c])
				{
					r++;
				}
				if (r - start > runs[c])
				{
					runs[c] = r - start;
					tops[c] = start;
				}
			}
		}
		return runs;
	}

	/**
	 * An upright outline that starts at its shoulders: somewhere in its first tenth it is HEADLESS times as wide as its
	 * median run. A Spiritual mage without his see-through hood is; a fire giant without his smoke is not (G14).
	 */
	static boolean headless(Outline o)
	{
		int[] runs = centreRuns(o, new double[o.rows]);
		List<Integer> all = new ArrayList<>();
		for (int r : runs)
		{
			if (r > 0)
			{
				all.add(r);
			}
		}
		int top = headStart(runs);
		int widest = 0;
		for (int r = top; r < o.rows && r <= top + o.rows / 10; r++)
		{
			widest = Math.max(widest, runs[r]);
		}
		return widest >= HEADLESS * median(all);
	}

	/** Each row's filled stretch across the centre line, and in mids its middle. */
	private static int[] centreRuns(Outline o, double[] mids)
	{
		int c0 = centreColumn(o);
		int[] runs = new int[o.rows];
		for (int r = 0; r < o.rows; r++)
		{
			if (!o.filled[r][c0])
			{
				continue;
			}
			int left = c0;
			int right = c0;
			while (left > 0 && o.filled[r][left - 1])
			{
				left--;
			}
			while (right < o.cols - 1 && o.filled[r][right + 1])
			{
				right++;
			}
			runs[r] = right - left + 1;
			mids[r] = (left + right + 1) / 2.0;
		}
		return runs;
	}

	/**
	 * The column of x 0, the model's own centre line (G14: a staff or shield at one side pulls the median column off the
	 * head), unless it holds under half the cells the median column does: a model set off to one side.
	 */
	private static int centreColumn(Outline o)
	{
		int median = medianColumn(o);
		int zero = (int) Math.floor(-o.minX / o.cell);
		return zero >= 0 && zero < o.cols && 2 * filledIn(o, zero) >= filledIn(o, median) ? zero : median;
	}

	private static int filledIn(Outline o, int col)
	{
		int n = 0;
		for (int r = 0; r < o.rows; r++)
		{
			n += o.filled[r][col] ? 1 : 0;
		}
		return n;
	}

	/**
	 * The column at which the running count of filled cells reaches half: the body's centre line (G3: the median,
	 * so a shield on one side does not pull it off the head). It always holds a filled cell: the count rises there.
	 */
	static int medianColumn(Outline o)
	{
		int sum = 0;
		for (int c = 0; c < o.cols; c++)
		{
			for (int r = 0; r < o.rows; r++)
			{
				if (o.filled[r][c])
				{
					sum++;
				}
			}
			if (2 * sum >= o.count)
			{
				return c;
			}
		}
		return o.cols - 1;
	}

	/**
	 * The first index whose run is at least HEAD_MIN of the median non-zero run. A non-empty outline always has one
	 * (the median run passes its own threshold; spec revision G7), so there is no not-found case.
	 */
	static int headStart(int[] runs)
	{
		List<Integer> nonzero = new ArrayList<>();
		for (int r : runs)
		{
			if (r > 0)
			{
				nonzero.add(r);
			}
		}
		double min = HEAD_MIN * median(nonzero);
		int i = 0;
		while (runs[i] == 0 || runs[i] < min)
		{
			i++;
		}
		return i;
	}

	/**
	 * The head's band (revision G1): the non-empty runs from start on, one step at a time, stopping once the band is
	 * as long as the median run in it, so a head about as tall as it is wide stops at the neck, before the shoulders
	 * and a demon's wings.
	 */
	static List<Integer> band(int[] runs, int start)
	{
		List<Integer> in = new ArrayList<>();
		List<Integer> sizes = new ArrayList<>();
		for (int i = start; i < runs.length; i++)
		{
			if (runs[i] > 0)
			{
				in.add(i);
				sizes.add(runs[i]);
			}
			if (i - start + 1 >= median(sizes))
			{
				break;
			}
		}
		return in;
	}

	/** The square's side: SHOULDERS times the head, but least to most. */
	private static double size(double head, double least, double most)
	{
		return Math.min(Math.max(SHOULDERS * head, least), most);
	}

	/** The upper median of a non-empty list. */
	private static int median(List<Integer> values)
	{
		List<Integer> sorted = new ArrayList<>(values);
		Collections.sort(sorted);
		return sorted.get(sorted.size() / 2);
	}

	/** The first index at which the running total passes cut. */
	private static int first(int[] counts, int cut)
	{
		int sum = 0;
		for (int i = 0; i < counts.length; i++)
		{
			sum += counts[i];
			if (sum > cut)
			{
				return i;
			}
		}
		return counts.length - 1;
	}

	/** The last index at which the running total from the end passes cut. */
	private static int last(int[] counts, int cut)
	{
		int sum = 0;
		for (int i = counts.length - 1; i >= 0; i--)
		{
			sum += counts[i];
			if (sum > cut)
			{
				return i;
			}
		}
		return 0;
	}
}
