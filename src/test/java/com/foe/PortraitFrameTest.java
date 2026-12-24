package com.foe;

import java.util.Arrays;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PortraitFrameTest
{
	/**
	 * A 1000 square (0..1000) as two triangles, and a 60 square dot far off at 5000..5060. The cell is 5060 / 128 =
	 * 39.5, so the dot fills 1 to 4 cells, under the 1% trim of the square's 676 (6 cells): trimmed, the dot is gone;
	 * untrimmed, it sets the bounds. It must fill at least one cell, or the trim mutant survives for the wrong reason.
	 */
	private static final float[] ACROSS = {0, 1000, 1000, 0, 5000, 5060, 5060, 5000};
	private static final float[] DOWN = {0, 0, 1000, 1000, 5000, 5000, 5060, 5060};
	private static final int[] A = {0, 0, 4, 4};
	private static final int[] B = {1, 2, 5, 6};
	private static final int[] C = {2, 3, 6, 7};

	@Test
	public void aSquareFillsItsOutline()
	{
		PortraitFrame.Outline o = PortraitFrame.outline(ACROSS, DOWN, A, B, C, Arrays.asList(0, 1));
		assertNotNull(o);
		assertEquals(PortraitFrame.GRID, o.cols);
		assertEquals(PortraitFrame.GRID, o.rows);
		assertTrue("nearly every cell: " + o.count, o.count > PortraitFrame.GRID * PortraitFrame.GRID * 9 / 10);
	}

	@Test
	public void noFaceIsNoOutline()
	{
		assertNull(PortraitFrame.outline(ACROSS, DOWN, A, B, C, Arrays.asList()));
	}

	/** Spec section 2: a few stray dots far off don't set the bounds; the whole square is the body's. */
	@Test
	public void aStrayDotIsTrimmedFromTheBounds()
	{
		PortraitFrame.Outline o = PortraitFrame.outline(ACROSS, DOWN, A, B, C, Arrays.asList(0, 1, 2, 3));
		int right = 0;
		for (int r = 0; r < o.rows; r++)
		{
			right = o.filled[r][o.cols - 1] ? 1 : right;
		}
		assertEquals("precondition: the dot fills a cell", 1, right);
		PortraitFrame.Square s = PortraitFrame.whole(o);
		assertEquals("left", 0, s.left, 50);
		assertEquals("top", 0, s.top, 50);
		assertEquals("side: the body's 1000, not the dot's 5060", 1000, s.side, 50);
		assertFalse(s.clamped);
	}

	@Test
	public void aWholeSquareIsCentredOnTheLongerSide()
	{
		// a 200 wide, 100 tall rectangle: the square is 200, centred down on the rectangle
		float[] across = {0, 200, 200, 0};
		float[] down = {0, 0, 100, 100};
		PortraitFrame.Outline o = PortraitFrame.outline(across, down, new int[]{0, 0}, new int[]{1, 2},
			new int[]{2, 3}, Arrays.asList(0, 1));
		PortraitFrame.Square s = PortraitFrame.whole(o);
		assertEquals(200, s.side, 4);
		assertEquals(0, s.left, 4);
		assertEquals("centred down: 50 - 100", -50, s.top, 4);
	}
}
