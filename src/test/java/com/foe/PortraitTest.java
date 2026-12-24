package com.foe;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import org.junit.Test;

public class PortraitTest
{
	private static final int RED = 0 << 10 | 7 << 7 | 64; // hue 0, full saturation, mid lightness
	private static final int BLUE = 43 << 10 | 7 << 7 | 64;

	/** One 100 wide square facing the camera, from y -100 (up) to 0, as two triangles. */
	private static Portrait.Mesh square(int colour, int colours3, boolean head)
	{
		return new Portrait.Mesh(new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0}, new float[4],
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{colour, colour},
			new int[]{colours3, colours3}, null, 2, head);
	}

	/** Adds an axis-aligned rectangle in the x-y plane (z 0) as two triangles. */
	private static void rect(List<float[]> v, List<int[]> f, List<Integer> colours,
		float x0, float y0, float x1, float y1, int colour)
	{
		int i = v.size();
		v.add(new float[]{x0, y0, 0});
		v.add(new float[]{x1, y0, 0});
		v.add(new float[]{x1, y1, 0});
		v.add(new float[]{x0, y1, 0});
		f.add(new int[]{i, i + 1, i + 2});
		f.add(new int[]{i, i + 2, i + 3});
		colours.add(colour);
		colours.add(colour);
	}

	/** Adds an axis-aligned rectangle in the z-y plane (x 0) as two triangles: a side-on panel. */
	private static void sideRect(List<float[]> v, List<int[]> f, List<Integer> colours,
		float z0, float y0, float z1, float y1, int colour)
	{
		int i = v.size();
		v.add(new float[]{0, y0, z0});
		v.add(new float[]{0, y0, z1});
		v.add(new float[]{0, y1, z1});
		v.add(new float[]{0, y1, z0});
		f.add(new int[]{i, i + 1, i + 2});
		f.add(new int[]{i, i + 2, i + 3});
		colours.add(colour);
		colours.add(colour);
	}

	/** Adds a triangle in the x-y plane (z 0). */
	private static void tri(List<float[]> v, List<int[]> f, List<Integer> colours,
		float[] p, float[] q, float[] r, int colour)
	{
		int i = v.size();
		v.add(new float[]{p[0], p[1], 0});
		v.add(new float[]{q[0], q[1], 0});
		v.add(new float[]{r[0], r[1], 0});
		f.add(new int[]{i, i + 1, i + 2});
		colours.add(colour);
	}

	private static Portrait.Mesh mesh(List<float[]> v, List<int[]> f,
		List<Integer> colours)
	{
		int n = v.size(), m = f.size();
		float[] x = new float[n], y = new float[n], z = new float[n];
		for (int i = 0; i < n; i++)
		{
			x[i] = v.get(i)[0];
			y[i] = v.get(i)[1];
			z[i] = v.get(i)[2];
		}
		int[] a = new int[m], b = new int[m], c = new int[m], col = new int[m], c3 = new int[m];
		for (int i = 0; i < m; i++)
		{
			a[i] = f.get(i)[0];
			b[i] = f.get(i)[1];
			c[i] = f.get(i)[2];
			col[i] = colours.get(i);
			c3[i] = -1;
		}
		return new Portrait.Mesh(x, y, z, a, b, c, col, c3, null, m, false);
	}

	/** Pixels of the portrait that are solid and red (the head, in these tests). */
	private static int redPixels(BufferedImage img)
	{
		int n = 0;
		for (int y = 0; y < img.getHeight(); y++)
		{
			for (int x = 0; x < img.getWidth(); x++)
			{
				int c = img.getRGB(x, y);
				if ((c >>> 24) >= 128 && (c >> 16 & 255) > 150 && (c & 255) < 100)
				{
					n++;
				}
			}
		}
		return n;
	}

	private static boolean red(int c)
	{
		return (c >>> 24) >= 128 && (c >> 16 & 255) > 150 && (c & 255) < 100;
	}

	@Test
	public void aHeadIsFittedWholeInTheFaceColour()
	{
		BufferedImage img = Portrait.render(square(RED, -1, true), 32);
		assertNotNull(img);
		assertEquals(32, img.getWidth());
		int centre = img.getRGB(16, 16);
		assertEquals(255, centre >>> 24);
		assertTrue("red dominates: " + Integer.toHexString(centre), (centre >> 16 & 255) > 150 && (centre >> 8 & 255) < 80);
	}

	@Test
	public void aPlainBodyIsFramedHeadAndShouldersFromTheTop()
	{
		// 100 wide, 400 tall: red to y -180, blue below. The head is as wide as the body, so 2.2 heads (220) is cut to
		// 0.42 of the height, a 168 square from y -417 to -249: only red, red to the bottom edge, clear beyond the sides.
		Portrait.Mesh body = new Portrait.Mesh(new float[]{-50, 50, 50, -50, 50, -50},
			new float[]{-400, -400, -180, -180, 0, 0}, new float[6],
			new int[]{0, 0, 3, 3}, new int[]{1, 2, 2, 4}, new int[]{2, 3, 4, 5},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null, 4, false);
		BufferedImage img = Portrait.render(body, 60);
		assertNotNull(img);
		for (int y = 0; y < 60; y++)
		{
			int c = img.getRGB(30, y);
			assertTrue("no blue at y " + y + ": " + Integer.toHexString(c), (c >>> 24) < 128 || (c & 255) < 120);
		}
		assertEquals("red reaches the bottom edge", 255, img.getRGB(30, 59) >>> 24);
		assertTrue("clear beyond the body's sides", (img.getRGB(2, 30) >>> 24) < 128);
	}

	/**
	 * Operator, in game 2026-10-10: a giant rat, a frog and a spider (no chathead) came out as polygon blobs, because
	 * the top of a creature on all fours is its back, not its head. A body longer than it is tall is drawn from the
	 * side and cropped at its front end, where its head is (the front is the smaller-z end: see the test below).
	 *
	 * <p>The rat here lies along z, 400 long and 40 tall, as one flat panel in the y-z plane: red from z -200 to -60
	 * (its head), blue behind. From the front the panel has no width at all, so only a side view can show it.
	 */
	@Test
	public void aCreatureOnAllFoursShowsItsHeadFromTheSide()
	{
		Portrait.Mesh rat = new Portrait.Mesh(new float[8],
			new float[]{-40, -40, 0, 0, -40, -40, 0, 0},
			new float[]{-200, -60, -60, -200, -60, 200, 200, -60},
			new int[]{0, 0, 4, 4}, new int[]{1, 2, 5, 6}, new int[]{2, 3, 6, 7},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null, 4, false);
		BufferedImage img = Portrait.render(rat, 60);
		assertNotNull(img);
		int red = 0;
		for (int y = 0; y < 60; y++)
		{
			for (int x = 0; x < 60; x++)
			{
				int c = img.getRGB(x, y);
				if ((c >>> 24) < 128)
				{
					continue;
				}
				assertTrue("only the head, no body, at " + x + "," + y + ": " + Integer.toHexString(c), (c & 255) < 120);
				red++;
			}
		}
		assertTrue("the head fills a good part of the square: " + red + " pixels", red > 600);
	}

	/**
	 * Addendum 20 (operator, in game): the side view fixed the rat and the frog but not the giant spider, whose legs
	 * spread it wider than it is long, so from the side it was a sliver. Low and wider than long is seen from above,
	 * whole. Width x, height y, length z.
	 */
	@Test
	public void theViewFollowsTheBodysShape()
	{
		assertEquals(Portrait.View.CHATHEAD, Portrait.View.of(true, 50, 10, 400));
		assertEquals("a human: tall", Portrait.View.UPRIGHT, Portrait.View.of(false, 60, 200, 40));
		assertEquals("as tall as long: upright", Portrait.View.UPRIGHT, Portrait.View.of(false, 60, 100, 100));
		assertEquals("a rat: low and long", Portrait.View.SIDE, Portrait.View.of(false, 60, 40, 400));
		assertEquals("as long as wide: side", Portrait.View.SIDE, Portrait.View.of(false, 120, 40, 120));
		// Spec addendum 23 (G4): TOP only for a flat, square body; every other low body is seen from the side, where its
		// face is. Measured in build/foe-gallery/index.tsv (width, height, length).
		assertEquals("low and wide but not square: side", Portrait.View.SIDE, Portrait.View.of(false, 300, 40, 160));
		assertEquals("spined kraken 15208: top", Portrait.View.TOP, Portrait.View.of(false, 1360, 414, 1292));
		assertEquals("scorpion 2479: top", Portrait.View.TOP, Portrait.View.of(false, 192, 59, 369));
		assertEquals("cockatrice 419: side", Portrait.View.SIDE, Portrait.View.of(false, 238, 187, 225));
		assertEquals("gryphon 14857: side", Portrait.View.SIDE, Portrait.View.of(false, 1244, 419, 798));
		assertEquals("giant frog 477: side", Portrait.View.SIDE, Portrait.View.of(false, 468, 63, 156));
		assertEquals("albatross 15224: side", Portrait.View.SIDE, Portrait.View.of(false, 376, 132, 168));
		// Measured in game 2026-10-10 (client.log, addendum 21): a lesser demon's wings and tail make it 5% longer than
		// it is tall, and it stands; a hellhound is 73% as tall as it is long, and is on all fours.
		assertEquals("lesser demon 7247: upright", Portrait.View.UPRIGHT, Portrait.View.of(false, 242, 490, 516));
		assertEquals("hellhound 7256: side", Portrait.View.SIDE, Portrait.View.of(false, 62, 143, 196));
		assertEquals("giant rat 2859: side", Portrait.View.SIDE, Portrait.View.of(false, 138, 83, 333));
		assertEquals("giant spider 3017: top", Portrait.View.TOP, Portrait.View.of(false, 186, 41, 176));
		assertEquals("black demon 7243: upright", Portrait.View.UPRIGHT, Portrait.View.of(false, 348, 553, 516));
		// Addendum 22: a rock crab is nearly a cube (123 x 112 x 124): no side, top or front crop shows it, so a body
		// whose longest side is within a quarter of its shortest is drawn whole from the front.
		assertEquals("rock crab 100: whole", Portrait.View.WHOLE, Portrait.View.of(false, 123, 112, 124));
		assertEquals("abyssal demon 7241 is not compact", Portrait.View.UPRIGHT, Portrait.View.of(false, 246, 272, 193));
	}

	@Test
	public void aCreatureWiderThanItIsLongIsSeenWholeFromAbove()
	{
		// A spider in the x-z plane: a red body, x and z from -30 to 30, and blue legs reaching out to x and z -130 to
		// 150. From above it is drawn whole. The body is 2 high and the whole 260 long (spec revision G5): a model with
		// no height gets no portrait, and one much wider than long is seen from the side.
		Portrait.Mesh spider = new Portrait.Mesh(
			new float[]{-30, 30, 30, -30, -150, -30, -30, -150, 30, 150, 150, 30},
			new float[]{-2, -2, -2, -2, 0, 0, 0, 0, 0, 0, 0, 0},
			new float[]{-130, -130, 130, 130, -10, -10, 10, 10, -10, -10, 10, 10},
			new int[]{0, 0, 4, 4, 8, 8}, new int[]{1, 2, 5, 6, 9, 10}, new int[]{2, 3, 6, 7, 10, 11},
			new int[]{RED, RED, BLUE, BLUE, BLUE, BLUE}, new int[]{-1, -1, -1, -1, -1, -1}, null, 6, false);
		assertEquals("precondition", Portrait.View.TOP, Portrait.View.of(false, 300, 2, 260));
		BufferedImage img = Portrait.render(spider, 60);
		assertNotNull(img);
		int centre = img.getRGB(30, 30);
		assertTrue("the body in the middle: " + Integer.toHexString(centre), (centre >>> 24) == 255 && (centre >> 16 & 255) > 150);
		int left = img.getRGB(4, 30), right = img.getRGB(55, 30);
		assertTrue("a leg reaches the left edge: " + Integer.toHexString(left), (left >>> 24) == 255 && (left & 255) > 150);
		assertTrue("and the right: " + Integer.toHexString(right), (right >>> 24) == 255 && (right & 255) > 150);
	}

	/** Spec addendum 23: a model with no height (a ground shadow, a hidden decal) gets no portrait. */
	@Test
	public void aFlatModelGetsNoPortrait()
	{
		Portrait.Mesh shadow = new Portrait.Mesh(new float[]{-50, 50, 50, -50}, new float[4],
			new float[]{-50, -50, 50, 50}, new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{RED, RED},
			new int[]{-1, -1}, null, 2, false);
		assertNull(Portrait.render(shadow, 32));
		assertTrue(Portrait.describe(shadow), Portrait.describe(shadow).startsWith("flat"));
	}

	/**
	 * Addendum 22 (operator, in game: a black unicorn): the side crop was centred on the mean height of the front, which
	 * on a tall animal falls between its head and its legs. It now starts at the top of the front, where the head is.
	 * A horse 400 long: red head high at the front (y -300 to -200), blue legs low (-90 to 0), and a red body behind
	 * (it reaches into the front slab, so only the legs are the thing to keep out).
	 */
	@Test
	public void theSideCropStartsAtTheTopOfTheFront()
	{
		Portrait.Mesh horse = new Portrait.Mesh(new float[12],
			new float[]{-300, -300, -200, -200, -90, -90, 0, 0, -200, -200, -100, -100},
			new float[]{-200, -100, -100, -200, -200, -100, -100, -200, -100, 200, 200, -100},
			new int[]{0, 0, 4, 4, 8, 8}, new int[]{1, 2, 5, 6, 9, 10}, new int[]{2, 3, 6, 7, 10, 11},
			new int[]{RED, RED, BLUE, BLUE, RED, RED}, new int[]{-1, -1, -1, -1, -1, -1}, null, 6, false);
		assertEquals("precondition", Portrait.View.SIDE, Portrait.View.of(false, 0, 300, 400));
		BufferedImage img = Portrait.render(horse, 60);
		assertNotNull(img);
		int red = 0;
		for (int y = 0; y < 60; y++)
		{
			for (int x = 0; x < 60; x++)
			{
				int c = img.getRGB(x, y);
				if ((c >>> 24) >= 128)
				{
					assertTrue("only the head, no legs, at " + x + "," + y + ": " + Integer.toHexString(c), (c & 255) < 120);
					red++;
				}
			}
		}
		assertTrue("the head is there: " + red, red > 600);
	}

	@Test
	public void anUprightBodyStillShowsItsTopFromTheFront()
	{
		// The rat's rule must not catch a body that stands: the 400-tall body of the crop test above, but given depth
		// (z from -50 to 50), is still taller than it is long, so it keeps the front view and the top crop.
		Portrait.Mesh body = new Portrait.Mesh(new float[]{-50, 50, 50, -50, 50, -50},
			new float[]{-400, -400, -200, -200, 0, 0}, new float[]{-50, -50, 50, 50, 50, 50},
			new int[]{0, 0, 3, 3}, new int[]{1, 2, 2, 4}, new int[]{2, 3, 4, 5},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null, 4, false);
		BufferedImage img = Portrait.render(body, 60);
		assertNotNull(img);
		assertEquals("red reaches the bottom edge, as the top crop draws it", 255, img.getRGB(30, 59) >>> 24);
		assertTrue("clear beyond the body's sides", (img.getRGB(2, 30) >>> 24) < 128);
	}

	@Test
	public void theNearerFaceIsDrawnOverTheFartherOne()
	{
		// Review finding 4 (M1): two squares in the same place, red at z +100 and blue at z -100. Smaller z is nearer
		// the viewer: that is the order the spike's yaw-0 dumps showed as every model's front (docs/probe/portrait.md).
		Portrait.Mesh m = new Portrait.Mesh(
			new float[]{-50, 50, 50, -50, -50, 50, 50, -50}, new float[]{-100, -100, 0, 0, -100, -100, 0, 0},
			new float[]{100, 100, 100, 100, -100, -100, -100, -100},
			new int[]{0, 0, 4, 4}, new int[]{1, 2, 5, 6}, new int[]{2, 3, 6, 7},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null, 4, true);
		int c = Portrait.render(m, 32).getRGB(16, 16);
		assertTrue("blue, the nearer, on top: " + Integer.toHexString(c), (c & 255) > 150 && (c >> 16 & 255) < 80);
	}

	@Test
	public void hiddenFacesDrawNothing()
	{
		assertNull(Portrait.render(square(RED, -2, true), 32));
	}

	@Test
	public void aTexturedFaceIsGreyAtItsLightLevel()
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0},
			new float[4], new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{RED, RED},
			new int[]{-1, -1}, new short[]{5, 5}, 2, true);
		int c = Portrait.render(m, 32).getRGB(16, 16);
		assertEquals("grey: " + Integer.toHexString(c), c >> 16 & 255, c & 255);
	}

	/**
	 * Spec addendum 23: the operator's gallery showed black and solid slabs (the Moons, the Bee Swarm, Branda, the
	 * grey-green slab under the warband): see-through faces drawn solid. A red chathead square, and in front of it
	 * (z -100) a blue one the same size, 200 of 255 see-through: the red shows through, tinted blue.
	 */
	@Test
	public void aSeeThroughFaceLetsWhatIsBehindItShow()
	{
		Portrait.Mesh m = new Portrait.Mesh(
			new float[]{-50, 50, 50, -50, -50, 50, 50, -50}, new float[]{-100, -100, 0, 0, -100, -100, 0, 0},
			new float[]{0, 0, 0, 0, -100, -100, -100, -100},
			new int[]{0, 0, 4, 4}, new int[]{1, 2, 5, 6}, new int[]{2, 3, 6, 7},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null,
			new byte[]{0, 0, (byte) 200, (byte) 200}, 4, true);
		int c = Portrait.render(m, 32).getRGB(16, 16);
		assertEquals("solid where the red is", 255, c >>> 24);
		assertTrue("the red shows through: " + Integer.toHexString(c), (c >> 16 & 255) > (c & 255));
		assertTrue("tinted by the blue: " + Integer.toHexString(c), (c & 255) > 20);
	}

	/** A face alone is as see-through as its transparency says: 200 of 255 leaves about 55 of opacity. */
	@Test
	public void aFaceAloneIsAsSeeThroughAsItsTransparency()
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0}, new float[4],
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{RED, RED}, new int[]{-1, -1}, null,
			new byte[]{(byte) 200, (byte) 200}, 2, true);
		int alpha = Portrait.render(m, 32).getRGB(16, 16) >>> 24;
		assertTrue("about 55 of 255: " + alpha, alpha > 40 && alpha < 70);
	}

	/**
	 * {@code alpha} itself, not only through the render: the render shifts it left 24 places, which drops any bits
	 * above the eighth, so a missing {@code & 255} (a negative byte for 128 to 255) cannot show in a picture.
	 */
	@Test
	public void alphaIsTheTransparencyTurnedRound()
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0, 0, 0, 0},
			new int[]{1, 1, 1, 1}, new int[]{2, 2, 2, 2}, new int[]{RED, RED, RED, RED}, null, null,
			new byte[]{0, 127, (byte) 200, (byte) 255}, 4, true);
		assertEquals(255, Portrait.alpha(m, 0));
		assertEquals(128, Portrait.alpha(m, 1));
		assertEquals(55, Portrait.alpha(m, 2));
		assertEquals(0, Portrait.alpha(m, 3));
		Portrait.Mesh none = new Portrait.Mesh(new float[3], new float[3], new float[3], new int[]{0}, new int[]{1},
			new int[]{2}, new int[]{RED}, null, null, null, 1, true);
		assertEquals("no transparencies at all: solid", 255, Portrait.alpha(none, 0));
	}

	/**
	 * Spec addendum 23: a see-through face is drawn, but does not frame. A blue slab twice the red square's size, in
	 * front of it, 200 see-through: the frame is the red square's, exactly as without the slab.
	 */
	@Test
	public void aSeeThroughSlabDoesNotMoveTheFrame()
	{
		Portrait.Mesh bare = square(RED, -1, true);
		Portrait.Mesh slab = new Portrait.Mesh(
			new float[]{-50, 50, 50, -50, -100, 100, 100, -100}, new float[]{-100, -100, 0, 0, -150, -150, 50, 50},
			new float[]{0, 0, 0, 0, -100, -100, -100, -100},
			new int[]{0, 0, 4, 4}, new int[]{1, 2, 5, 6}, new int[]{2, 3, 6, 7},
			new int[]{RED, RED, BLUE, BLUE}, new int[]{-1, -1, -1, -1}, null,
			new byte[]{0, 0, (byte) 200, (byte) 200}, 4, true);
		PortraitFrame.Square a = Portrait.framing(bare).square;
		PortraitFrame.Square b = Portrait.framing(slab).square;
		assertEquals(a.left, b.left, 1e-9);
		assertEquals(a.top, b.top, 1e-9);
		assertEquals(a.side, b.side, 1e-9);
	}

	/**
	 * Measured over the saved gallery (spec revision 2026-12-24): the Moons, Vardorvis, the Wardens and the skeletal
	 * wyverns carry a box at transparency 254, which the player never sees. It neither frames nor picks the view: a
	 * tall body inside a long invisible box is still seen from the front.
	 */
	@Test
	public void anInvisibleBoxIsNoPartOfTheModel()
	{
		float[] x = {-50, 50, 50, -50, -400, 400, 400, -400};
		float[] y = {-300, -300, 0, 0, -10, -10, 0, 0};
		float[] z = {0, 0, 0, 0, -900, -900, 900, 900};
		int[] a = {0, 0, 4, 4}, b = {1, 2, 5, 6}, c = {2, 3, 6, 7}, colours = {RED, RED, BLUE, BLUE};
		Portrait.Mesh boxed = new Portrait.Mesh(x, y, z, a, b, c, colours, null, null,
			new byte[]{0, 0, (byte) 254, (byte) 254}, 4, false);
		assertEquals("UPRIGHT (width 100, height 300, length 0)", Portrait.describe(boxed));
		Portrait.Mesh onlyBox = new Portrait.Mesh(x, y, z, a, b, c, colours, null, null,
			new byte[]{(byte) 254, (byte) 254, (byte) 254, (byte) 254}, 4, false);
		assertNull("nothing to see is no portrait, not an empty picture", Portrait.render(onlyBox, 32));
	}

	/**
	 * Measured (same revision): a ghost, jelly or ice giant is a see-through body with a few solid scraps (eyes, a
	 * belt). The scraps must not frame it. A 100 square see-through body with a 10 square solid scrap in one corner.
	 */
	@Test
	public void aFewSolidScrapsDoNotFrameASeeThroughBody()
	{
		Portrait.Mesh ghost = new Portrait.Mesh(
			new float[]{-50, 50, 50, -50, -50, -40, -40, -50}, new float[]{-100, -100, 0, 0, -100, -100, -90, -90},
			new float[8], new int[]{0, 0, 4, 4}, new int[]{1, 2, 5, 6}, new int[]{2, 3, 6, 7},
			new int[]{BLUE, BLUE, RED, RED}, null, null, new byte[]{100, 100, 0, 0}, 4, true);
		assertEquals("the body's 100, not the scrap's 10", 100, Portrait.framing(ghost).square.side, 4);
	}

	/** Spec addendum 23: faces seen exactly edge-on fill nothing, so there is no portrait, not an empty picture. */
	@Test
	public void aModelSeenEdgeOnGetsNoPortrait()
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[3], new float[]{0, -300, -150}, new float[]{0, 0, 90},
			new int[]{0}, new int[]{1}, new int[]{2}, new int[]{RED}, new int[]{-1}, null, 1, false);
		assertNull(Portrait.render(m, 32));
	}

	/** A model that is see-through all over (a ghost) still frames, on all its faces, and still draws. */
	@Test
	public void aWhollySeeThroughModelStillFrames()
	{
		Portrait.Mesh m = new Portrait.Mesh(new float[]{-50, 50, 50, -50}, new float[]{-100, -100, 0, 0}, new float[4],
			new int[]{0, 0}, new int[]{1, 2}, new int[]{2, 3}, new int[]{RED, RED}, new int[]{-1, -1}, null,
			new byte[]{(byte) 200, (byte) 200}, 2, true);
		assertNotNull(Portrait.framing(m));
		assertEquals(100, Portrait.framing(m).square.side, 4);
	}

	/** Operator's gallery: pyrefiends, antelopes and unicorns showed only horns. A tall thin horn is not the head. */
	@Test
	public void aHornDoesNotSetTheTop()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -50, -300, 50, 0, BLUE);                                  // torso
		rect(v, f, col, -40, -380, 40, -300, RED);                                // head
		tri(v, f, col, new float[]{-3, -380}, new float[]{3, -380}, new float[]{0, -560}, BLUE); // horn
		Portrait.Mesh m = mesh(v, f, col);
		BufferedImage img = Portrait.render(m, 60);
		assertTrue("the head is near the top, under a small margin", red(img.getRGB(30, 8)));
		assertTrue("and fills the frame well: " + redPixels(img), redPixels(img) > 600);
	}

	/** Operator: winged demons sat low with empty space above. Wingtips rising over the head don't set the top. */
	@Test
	public void wingtipsDoNotSetTheTop()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -50, -300, 50, 0, BLUE);                                  // torso
		rect(v, f, col, -25, -380, 25, -300, RED);                                // head
		tri(v, f, col, new float[]{-50, -300}, new float[]{-50, -250}, new float[]{-200, -460}, BLUE); // left wing
		tri(v, f, col, new float[]{50, -300}, new float[]{50, -250}, new float[]{200, -460}, BLUE);    // right wing
		BufferedImage img = Portrait.render(mesh(v, f, col), 60);
		assertTrue("the head is near the top, not under the wingtips", red(img.getRGB(30, 8)));
		assertTrue("and close: " + redPixels(img), redPixels(img) > 600);
	}

	/** Operator: Zalcano, Hespori, Eldric: sparks around the body shrank it. Far dots don't move the frame. */
	@Test
	public void farDotsDoNotMoveTheUprightFrame()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -50, -300, 50, 0, BLUE);
		rect(v, f, col, -40, -380, 40, -300, RED);
		PortraitFrame.Square bare = Portrait.framing(mesh(v, f, col)).square;
		for (float[] d : new float[][]{{-300, -700}, {300, -700}, {-300, 300}, {300, 300}})
		{
			rect(v, f, col, d[0], d[1], d[0] + 4, d[1] + 4, BLUE);
		}
		PortraitFrame.Square dotted = Portrait.framing(mesh(v, f, col)).square;
		assertEquals("side within 15%", bare.side, dotted.side, bare.side * 0.15);
		assertEquals("top within 15 units", bare.top, dotted.top, 15);
		assertEquals("centre within 15 units", bare.left + bare.side / 2, dotted.left + dotted.side / 2, 15);
	}

	/** Operator: tribesmen, goblins and aviansies showed only a spear. A spear held forward is not the head. */
	@Test
	public void aSpearHeldForwardIsNotTheHead()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 300, 0, BLUE);    // body
		sideRect(v, f, col, -200, -150, -100, -60, RED);  // head
		sideRect(v, f, col, -500, -127, -100, -114, BLUE); // spear, 2 cells thick (a cell is 6.25): thinner fills none
		Portrait.Mesh m = mesh(v, f, col);
		assertEquals("precondition", Portrait.View.SIDE, Portrait.View.of(false, 0, 150, 800));
		assertTrue("the head fills the frame: " + redPixels(Portrait.render(m, 60)),
			redPixels(Portrait.render(m, 60)) > 400);
	}

	/** Operator: almost every dragon showed only a wing. A tall wing behind the head is not the head. */
	@Test
	public void aDragonsWingIsNotItsHead()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 500, 0, BLUE);    // body
		sideRect(v, f, col, -250, -130, -100, -70, RED);  // head and snout
		int i = v.size();                                   // wing: z -150..100 at the root, up to y -500 at z -50
		v.add(new float[]{0, -100, -150});
		v.add(new float[]{0, -100, 100});
		v.add(new float[]{0, -500, -50});
		f.add(new int[]{i, i + 1, i + 2});
		col.add(BLUE);
		Portrait.Mesh m = mesh(v, f, col);
		assertEquals("precondition", Portrait.View.SIDE, Portrait.View.of(false, 0, 500, 750));
		assertTrue("the head, not the wing: " + redPixels(Portrait.render(m, 60)),
			redPixels(Portrait.render(m, 60)) > 400);
	}

	/** Operator: snakes were a sliver at the top of the frame. A long thin body's head is drawn large. */
	@Test
	public void aSnakesHeadIsDrawnLarge()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -400, -20, -340, 0, RED);  // head
		sideRect(v, f, col, -340, -20, 400, 0, BLUE);  // body
		assertTrue("the head is large: " + redPixels(Portrait.render(mesh(v, f, col), 60)),
			redPixels(Portrait.render(mesh(v, f, col), 60)) > 600);
	}

	/**
	 * The saved gallery (spec revision G10): a Jungle horror's or a robed mage's top is as wide as its body, and a
	 * horned demon's as wide as its horns, so 2.2 heads showed the whole monster and a tiny face.
	 */
	@Test
	public void aHeadAsWideAsTheBodyStillGetsACloseFrame()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -100, -400, 100, 0, RED);
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertEquals(400 * PortraitFrame.TALL_MAX, s.side, 8);
		assertTrue("said to be cut", s.clamped);
	}

	/** The same revision: Eldric, the Fire elemental and the Spinolyp framed on one small piece at the top. */
	@Test
	public void aSmallPieceOnTopIsNotFramedAlone()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -50, -340, 50, 0, BLUE);
		rect(v, f, col, -10, -400, 10, -380, RED); // a 20 square floating over it: a fifth of the body's width
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertEquals(400 * PortraitFrame.TALL_MIN, s.side, 8);
	}

	/** The same revision: a dragon's, bird's or rat's frame was its nostril or beak tip, for a snout tapers. */
	@Test
	public void aTaperingSnoutIsNotFramedAlone()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 60, 0, BLUE);
		int i = v.size(); // a snout from the full height at z -100 to a point at z -260
		v.add(new float[]{0, -100, -100});
		v.add(new float[]{0, 0, -100});
		v.add(new float[]{0, -50, -260});
		f.add(new int[]{i, i + 1, i + 2});
		col.add(RED);
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertEquals("the body is 100 deep", 100 * PortraitFrame.LONG_MIN, s.side, 8);
		// the snout counts from where it is a fifth of the body's depth, z -228: its thinner tip may be cut
		assertEquals("just ahead of the snout, so the room goes to the head", -228 - s.side * PortraitFrame.MARGIN, s.left,
			8);
	}

	/** The same revision: a gryphon's crown and a rat's brow rise behind the snout, and were cut off above it. */
	@Test
	public void aBrowBehindTheSnoutIsInTheFrame()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 300, 0, BLUE);
		sideRect(v, f, col, -160, -140, -100, -60, BLUE); // the skull
		sideRect(v, f, col, -200, -90, -160, -60, RED);   // the snout
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertTrue("the top of the skull, -140, is in the frame: " + s.top, s.top < -140);
		assertTrue("and so is the snout: " + (s.top + s.side), s.top + s.side > -60);
	}

	/** ...but a wing that rises over the front of the head does not carry the frame up off it. */
	@Test
	public void aWingOverTheHeadDoesNotLiftTheFrameOffIt()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 500, 0, BLUE);
		sideRect(v, f, col, -220, -130, -100, -70, RED);
		sideRect(v, f, col, -205, -600, -190, -70, BLUE);
		assertTrue(redPixels(Portrait.render(mesh(v, f, col), 60)) > 400);
	}

	/**
	 * The same revision: tribesmen, goblins and aviansies hold a spear or club forward, which made them longer than
	 * tall, and they were seen from the side, at the spear. A body's length is where it is thick.
	 */
	@Test
	public void aStandingBodyWithASpearForwardIsSeenFromTheFront()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -25, -200, 25, 0, BLUE);    // a body 200 tall, 50 deep
		rect(v, f, col, -30, -200, 30, 0, BLUE);        // and 60 wide
		sideRect(v, f, col, -300, -124, -25, -116, BLUE); // a spear: 325 long in all, past LOW
		String said = Portrait.describe(mesh(v, f, col));
		assertTrue(said, said.startsWith("UPRIGHT"));
	}

	/**
	 * The same revision: from the side an araxyte, a kalphite or a crab is a tangle of forelegs. Legs out to both
	 * sides, several along the body, are seen from above; a wyvern as low and broad, with one wing a side, is not.
	 */
	@Test
	public void legsOutToTheSidesAreSeenFromAbove()
	{
		assertTrue(Portrait.describe(broad(4, 200)), Portrait.describe(broad(4, 200)).startsWith("TOP"));
		assertTrue(Portrait.describe(broad(1, 200)), Portrait.describe(broad(1, 200)).startsWith("SIDE"));
		// a beast 160 high and 200 wide stands on its legs, however many a line along it crosses
		assertTrue(Portrait.describe(broad(4, 100)), Portrait.describe(broad(4, 100)).startsWith("SIDE"));
	}

	/** 300 long and 160 high, too high for FLAT: a body with this many legs, or wings, out to x -reach and reach. */
	private static Portrait.Mesh broad(int legs, float reach)
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		sideRect(v, f, new ArrayList<>(), -150, -160, 150, 0, RED); // its side, so there is something to see from there
		float[][] parts = new float[legs + 1][];
		parts[0] = new float[]{-40, -150, 40, 150};
		for (int i = 0; i < legs; i++)
		{
			float z = -120 + i * 70;
			parts[i + 1] = new float[]{-reach, z, reach, z + 30};
		}
		for (float[] p : parts)
		{
			int i = v.size();
			v.add(new float[]{p[0], -160, p[1]});
			v.add(new float[]{p[2], -160, p[1]});
			v.add(new float[]{p[2], 0, p[3]});
			v.add(new float[]{p[0], 0, p[3]});
			f.add(new int[]{i, i + 1, i + 2});
			f.add(new int[]{i, i + 2, i + 3});
		}
		List<Integer> col = new ArrayList<>();
		for (int i = 0; i < f.size(); i++)
		{
			col.add(RED);
		}
		return mesh(v, f, col);
	}

	/** The same revision: a small bird's or a snake's body is so thin that its frame was a beak. */
	@Test
	public void aThinBodyIsNotFramedOnItsBeak()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -20, 100, 0, BLUE);
		sideRect(v, f, col, -110, -12, -100, -8, RED);
		assertEquals("a fifth of the length", 210 * PortraitFrame.THIN_LENGTH, Portrait.framing(mesh(v, f, col)).square.side,
			5);
	}

	/**
	 * The saved gallery (spec revision G13): K'ril, Bree and the Justiciar hold a blade forward at one side, too thick
	 * for HEAD_MIN to skip, and it was framed as the head. A head is on the centre line; this blade is 150 off it.
	 */
	@Test
	public void aThickBladeHeldToOneSideIsNotTheHead()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -100, -100, 300, 0, BLUE);
		sideRect(v, f, col, -200, -150, -100, -60, RED);
		int blade = v.size();
		sideRect(v, f, col, -500, -100, -150, -50, BLUE);
		for (int i = blade; i < v.size(); i++)
		{
			v.get(i)[0] = 150;
		}
		Portrait.Mesh m = mesh(v, f, col);
		assertTrue("precondition", Portrait.describe(m).startsWith("SIDE"));
		PortraitFrame.Square s = Portrait.framing(m).square;
		assertEquals("just ahead of the head, not of the blade", -200 - s.side * PortraitFrame.MARGIN, s.left, 8);
	}

	/** The same revision: an aviansie's weapon is as thick as a limb, so only its place, at one side, tells it apart. */
	@Test
	public void aStandingBodyWithAThickWeaponAtItsSideIsSeenFromTheFront()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -40, -200, 40, 0, BLUE);
		rect(v, f, col, -30, -200, 30, 0, BLUE);
		int weapon = v.size();
		sideRect(v, f, col, -260, -140, 0, -60, BLUE);
		for (int i = weapon; i < v.size(); i++)
		{
			v.get(i)[0] = 90;
		}
		String said = Portrait.describe(mesh(v, f, col));
		assertTrue(said, said.startsWith("UPRIGHT"));
	}

	/** The same revision: the Kalphite Worker's thick part is short, so it "stood", and was seen from the front. */
	@Test
	public void aShortLeggedBodyIsStillSeenFromAbove()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		sideRect(v, f, col, -50, -160, 50, 0, RED);
		sideRect(v, f, col, -200, -84, -50, -76, RED); // a feeler
		for (float z : new float[]{-45, -10, 25})
		{
			int i = v.size();
			v.add(new float[]{-200, -10, z});
			v.add(new float[]{200, -10, z});
			v.add(new float[]{200, -10, z + 15});
			v.add(new float[]{-200, -10, z + 15});
			f.add(new int[]{i, i + 1, i + 2});
			f.add(new int[]{i, i + 2, i + 3});
			col.add(BLUE);
			col.add(BLUE);
		}
		String said = Portrait.describe(mesh(v, f, col));
		assertTrue(said, said.startsWith("TOP"));
	}

	/**
	 * The saved gallery (spec revision G14): a Spiritual mage's hood was cut off, for his staff pulled the median column
	 * off his head. The head is on the model's centre line, whatever a big shield or staff at one side weighs.
	 */
	@Test
	public void aBigShieldAtOneSideDoesNotPullTheFrameOffTheHead()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -50, -300, 50, 0, BLUE);
		rect(v, f, col, -30, -380, 30, -300, RED);
		rect(v, f, col, 60, -250, 330, 0, BLUE); // the shield, more than half the filled cells
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertEquals("the head's top", -380 - s.side * PortraitFrame.MARGIN, s.top, 8);
		assertEquals("the head's centre", 0, s.left + s.side / 2, 8);
	}

	/**
	 * The same revision: a Spiritual mage's hood is see-through (140), and he was framed from the shoulders. Where the
	 * solid part has no head, the see-through part is it.
	 */
	@Test
	public void aSeeThroughHoodIsTheHeadWhenThereIsNoOther()
	{
		PortraitFrame.Square s = Portrait.framing(topped(false)).square;
		assertEquals("the hood's top", -400 - s.side * PortraitFrame.MARGIN, s.top, 6);
	}

	/** ...but a fire giant has a head under his see-through smoke, and the smoke does not push it down the frame. */
	@Test
	public void seeThroughSmokeOverAHeadDoesNotSetTheTop()
	{
		PortraitFrame.Square s = Portrait.framing(topped(true)).square;
		assertEquals("the head's top", -340 - s.side * PortraitFrame.MARGIN, s.top, 6);
	}

	/** Wide shoulders over a narrower robe, a see-through 60 square on top, and between them a solid head or not. */
	private static Portrait.Mesh topped(boolean head)
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -40, -220, 40, 0, BLUE);
		rect(v, f, col, -90, -280, 90, -220, BLUE);
		if (head)
		{
			rect(v, f, col, -30, -340, 30, -280, BLUE);
		}
		int solid = f.size();
		rect(v, f, col, -30, -400, 30, head ? -340 : -280, RED);
		Portrait.Mesh m = mesh(v, f, col);
		byte[] t = new byte[m.faces];
		java.util.Arrays.fill(t, solid, t.length, (byte) 140);
		return new Portrait.Mesh(m.x, m.y, m.z, m.a, m.b, m.c, m.colours1, m.colours3, null, t, m.faces, false);
	}

	/**
	 * The same revision: a bat or a body with its arms spread is far wider than it is tall, and mostly head, so 0.42
	 * of its height was a nose, and its ears, off the centre line, were cut. 260 across the arms, 120 tall.
	 */
	@Test
	public void aSpreadBodyIsFramedOnItsWholeHeight()
	{
		List<float[]> v = new ArrayList<>();
		List<int[]> f = new ArrayList<>();
		List<Integer> col = new ArrayList<>();
		rect(v, f, col, -30, -100, 30, 0, RED);
		rect(v, f, col, -130, -40, 130, -30, BLUE);
		rect(v, f, col, -30, -120, -15, -100, BLUE); // the ears
		rect(v, f, col, 15, -120, 30, -100, BLUE);
		PortraitFrame.Square s = Portrait.framing(mesh(v, f, col)).square;
		assertEquals("2.2 heads", 60 * PortraitFrame.SHOULDERS, s.side, 8);
		assertTrue("the ears' tips, -120, are in the frame: " + s.top, s.top < -120);
	}

	/** Review of this branch: the debug line said a view for a model that got no portrait. */
	@Test
	public void aModelThatGetsNoPortraitIsNotSaidToHaveAView()
	{
		Portrait.Mesh edgeOn = new Portrait.Mesh(new float[3], new float[]{0, -300, -150}, new float[]{0, 0, 90},
			new int[]{0}, new int[]{1}, new int[]{2}, new int[]{RED}, new int[]{-1}, null, 1, false);
		assertNull(Portrait.render(edgeOn, 32));
		assertTrue(Portrait.describe(edgeOn), Portrait.describe(edgeOn).startsWith("flat"));
	}

	@Test
	public void lightnessRunsBlackToWhite()
	{
		assertEquals(0, Portrait.hslToRgb(0));
		int white = Portrait.hslToRgb(127);
		assertTrue(Integer.toHexString(white), (white >> 16 & 255) > 240 && (white & 255) > 240);
	}
}
