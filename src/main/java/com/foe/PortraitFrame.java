package com.foe;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.util.ArrayList;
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
	/** Space over the head, as a share of the square. */
	static final double MARGIN = 0.1;

	/** A square, in the view's projected model units. */
	static final class Square
	{
		final double left, top, side;
		/** True when a head-and-shoulders square came out larger than the whole body and was cut to it. */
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
	 * An upright body (spec section 4, revisions G1 and G3): its centre line is the median column of the filled
	 * cells; each row's run is the filled stretch across that line; the head starts at the first row whose run is
	 * HEAD_MIN of the median run, so a horn or spike above it (thin) and wingtips (off the line) are skipped.
	 */
	static Square upright(Outline o)
	{
		int c0 = medianColumn(o);
		int[] runs = new int[o.rows];
		double[] mids = new double[o.rows];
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
		int top = headStart(runs);
		List<Integer> band = band(runs, top);
		double centre = 0;
		List<Integer> sizes = new ArrayList<>();
		for (int r : band)
		{
			centre += mids[r];
			sizes.add(runs[r]);
		}
		return around(o, o.x(centre / band.size()), o.y(top), median(sizes) * o.cell);
	}

	/**
	 * A body seen from the side, the front on the left (spec section 4): each column's run is its tallest filled
	 * stretch; the head starts at the first column from the front whose run is HEAD_MIN of the median run, so a spear
	 * or lance held forward (thin) is skipped, and a dragon's wing (behind the head) never sets the frame.
	 */
	static Square side(Outline o)
	{
		int[] runs = new int[o.cols];
		int[] tops = new int[o.cols];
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
		int front = headStart(runs);
		List<Integer> band = band(runs, front);
		double centre = 0;
		int top = Integer.MAX_VALUE;
		List<Integer> sizes = new ArrayList<>();
		for (int c : band)
		{
			centre += c + 0.5;
			top = Math.min(top, tops[c]);
			sizes.add(runs[c]);
		}
		return around(o, o.x(centre / band.size()), o.y(top), median(sizes) * o.cell);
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

	/** Head and shoulders: SHOULDERS times the head, centred across on it, MARGIN of it above the head's top. */
	private static Square around(Outline o, double centre, double top, double head)
	{
		double[] t = trimmed(o);
		double most = Math.max(t[2] - t[0], t[3] - t[1]);
		double side = SHOULDERS * head;
		boolean clamped = side > most;
		if (clamped)
		{
			side = most;
		}
		return new Square(centre - side / 2, top - MARGIN * side, side, clamped);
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
